package br.com.mundoviagens.reservas.service;
import br.com.mundoviagens.reservas.client.*;
import br.com.mundoviagens.reservas.domain.*;
import br.com.mundoviagens.reservas.repository.*;
import br.com.mundoviagens.reservas.web.Dtos.*;
import org.slf4j.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
import java.time.*;
import java.math.*;
import java.util.*;

/**
 * Orquestra a reserva entre os microsserviços: verifica o usuário (usuarios-service), ocupa o assento
 * (voos-service) e o quarto (hoteis-service) e só então grava a reserva. Se algum passo falhar,
 * desfaz o que já foi ocupado nos outros serviços (compensação).
 */
@Service
public class ReservaService {
    private static final Logger log=LoggerFactory.getLogger(ReservaService.class);
    private final ReservaRepository reservas;
    private final CancelamentoRepository cancelamentos;
    private final UsuarioLockRepository locks;
    private final UsuariosClient usuarios;
    private final VoosClient voos;
    private final HoteisClient hoteis;
    private final Clock clock;
    private final TransactionTemplate tx;
    public ReservaService(ReservaRepository reservas, CancelamentoRepository cancelamentos, UsuarioLockRepository locks,
                          UsuariosClient usuarios, VoosClient voos, HoteisClient hoteis, Clock clock, PlatformTransactionManager txManager) {
        this.reservas=reservas; this.cancelamentos=cancelamentos; this.locks=locks;
        this.usuarios=usuarios; this.voos=voos; this.hoteis=hoteis; this.clock=clock; this.tx=new TransactionTemplate(txManager);
    }
    public ReservaResponse create(UUID userId, ReservaRequest request) {
        UUID id=UUID.randomUUID();
        boolean[] remoteStarted={false};
        try {
            // A confirmação (commit) também fica dentro do try: se falhar, o assento e o quarto são liberados.
            return tx.execute(status -> {
                lockUser(userId);
                if (usuarios.get(userId).bloqueado()) throw new ResponseStatusException(FORBIDDEN, "Conta bloqueada para novas reservas");
                remoteStarted[0]=true;
                var flight=voos.reserveSeat(request.flightId(), id);
                var hotel=request.hotelId() == null ? null
                    : hoteis.reserveRoom(request.hotelId(), id, flight.dataChegada(), flight.destino());
                Reserva r=new Reserva(); r.setId(id); r.setUserId(userId); r.setFlightId(flight.id()); r.setHotelId(request.hotelId());
                FlightDetails details=new FlightDetails();
                details.setOrigem(flight.origem()); details.setDestino(flight.destino());
                details.setDataPartida(flight.dataPartida()); details.setDataChegada(flight.dataChegada());
                details.setPreco(flight.preco()); details.setAssentosDisponiveis(flight.assentosDisponiveis());
                r.setFlightDetails(details);
                if (hotel != null) {
                    HotelDetails hd=new HotelDetails(); hd.setNome(hotel.nome()); hd.setCidade(hotel.cidade());
                    hd.setPrecoDiaria(hotel.precoDiaria()); r.setHotelDetails(hd);
                }
                r.setTotal(flight.preco().add(hotel == null ? BigDecimal.ZERO : hotel.precoDiaria().multiply(BigDecimal.valueOf(3))));
                r.setPaymentMethod(request.paymentMethod()); r.setCreatedAt(clock.instant());
                // Pagamento e emissão simulados, conforme o fluxo original.
                r.setStatus(request.paymentMethod() == PaymentMethod.cartao ? ReservaStatus.confirmada : ReservaStatus.pendente_pagamento);
                if (r.getStatus() == ReservaStatus.confirmada) r.setTicketId(issueTicket());
                return ReservaResponse.from(reservas.saveAndFlush(r));
            });
        } catch (RuntimeException ex) {
            if (remoteStarted[0]) undo(id, request.hotelId() != null);
            throw ex;
        }
    }
    @Transactional(readOnly=true)
    public List<ReservaResponse> mine(UUID userId) { return reservas.findByUserIdOrderByCreatedAtDesc(userId).stream().map(ReservaResponse::from).toList(); }
    @Transactional(readOnly=true)
    public List<ReservaResponse> all() { return reservas.findAllByOrderByCreatedAtDesc().stream().map(ReservaResponse::from).toList(); }
    @Transactional
    public ReservaResponse confirm(UUID id) {
        Reserva r=lockReserva(id);
        if (r.getStatus() == ReservaStatus.cancelada) throw new ResponseStatusException(CONFLICT, "Reserva cancelada não pode ser confirmada");
        if (r.getStatus() == ReservaStatus.confirmada) return ReservaResponse.from(r);
        if (!r.getFlightDetails().getDataPartida().isAfter(clock.instant())) throw new ResponseStatusException(CONFLICT, "Este voo já partiu");
        r.setStatus(ReservaStatus.confirmada); r.setTicketId(issueTicket());
        return ReservaResponse.from(r);
    }
    public ReservaResponse cancel(UUID id, UUID actorId, boolean admin) {
        // Se um dos serviços chamados falhar, nada é gravado aqui e o cliente pode repetir a operação.
        return tx.execute(status -> {
            UUID ownerId=reservas.findOwnerIdById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Reserva não encontrada"));
            if (!admin && !ownerId.equals(actorId)) throw new ResponseStatusException(FORBIDDEN, "Reserva pertence a outro usuário");
            // Serializa cancelamentos e criação por usuário, inclusive em requisições simultâneas.
            lockUser(ownerId);
            Reserva r=lockReserva(id);
            if (r.getStatus() == ReservaStatus.cancelada) return ReservaResponse.from(r);
            Instant now=clock.instant(), departure=r.getFlightDetails().getDataPartida();
            if (!departure.isAfter(now)) throw new ResponseStatusException(CONFLICT, "Não é possível cancelar após a partida");
            boolean late=Duration.between(now, departure).compareTo(Duration.ofHours(48)) < 0;
            r.setMulta(late ? r.getTotal().multiply(new BigDecimal("0.20")).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO);
            r.setStatus(ReservaStatus.cancelada); r.setTicketId(null);
            Cancelamento cancelamento=new Cancelamento(); cancelamento.setUserId(ownerId); cancelamento.setReserva(r); cancelamento.setDataCancelamento(now);
            cancelamentos.saveAndFlush(cancelamento);
            long count=cancelamentos.countByUserIdAndDataCancelamentoGreaterThanAndDataCancelamentoLessThanEqual(ownerId, now.minus(Duration.ofDays(30)), now);
            if (count >= 3) usuarios.block(ownerId);
            voos.releaseSeat(id);
            if (r.getHotelId() != null) hoteis.releaseRoom(id);
            return ReservaResponse.from(r);
        });
    }
    private void undo(UUID id, boolean hasHotel) {
        try { voos.undoSeat(id); } catch (RuntimeException ex) { log.warn("Não foi possível liberar o assento da reserva {} não concluída", id, ex); }
        if (!hasHotel) return;
        try { hoteis.undoRoom(id); } catch (RuntimeException ex) { log.warn("Não foi possível liberar o quarto da reserva {} não concluída", id, ex); }
    }
    private void lockUser(UUID id) {
        locks.insertIfAbsent(id);
        locks.findLockedById(id).orElseThrow();
    }
    private Reserva lockReserva(UUID id) { return reservas.findLockedById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Reserva não encontrada")); }
    private String issueTicket() { return "TKT-"+UUID.randomUUID(); }
}

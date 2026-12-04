package br.com.mundoviagens.hoteis.service;
import br.com.mundoviagens.hoteis.domain.*;
import br.com.mundoviagens.hoteis.repository.*;
import br.com.mundoviagens.hoteis.web.Dtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
import java.time.*;
import java.util.*;
@Service
@Transactional
public class HotelService {
    private static final Duration STAY=Duration.ofDays(3);
    private final HotelRepository hotels;
    private final OcupacaoRepository ocupacoes;
    public HotelService(HotelRepository hotels, OcupacaoRepository ocupacoes) { this.hotels=hotels; this.ocupacoes=ocupacoes; }
    @Transactional(readOnly=true)
    public List<HotelResponse> list(String cidade) {
        return hotels.findAllByOrderByNome().stream()
            .filter(h -> cidade == null || cidade.isBlank() || CityNames.same(h.getCidade(), cidade))
            .map(HotelResponse::from).toList();
    }
    @Transactional(readOnly=true)
    public HotelResponse get(UUID id) { return HotelResponse.from(find(id)); }
    public HotelResponse create(HotelRequest request) { return save(new Hotel(), request); }
    public HotelResponse update(UUID id, HotelRequest request) { return save(lock(id), request); }
    private HotelResponse save(Hotel hotel, HotelRequest request) {
        hotel.setNome(request.nome().strip()); hotel.setCidade(request.cidade().strip());
        hotel.setPrecoDiaria(request.precoDiaria()); hotel.setQuartosTotais(request.quartosTotais());
        return HotelResponse.from(hotels.save(hotel));
    }
    public void delete(UUID id) {
        Hotel hotel=lock(id);
        if (ocupacoes.existsByHotelId(id)) throw new ResponseStatusException(CONFLICT, "Hotel vinculado a reservas não pode ser excluído");
        hotels.delete(hotel);
    }
    /**
     * Ocupa um quarto por 3 diárias para a reserva informada. Idempotente pelo reservaId.
     * Retorna os dados do hotel no momento da reserva, que o serviço de reservas guarda como histórico.
     */
    public HotelResponse reserveRoom(UUID hotelId, OcupacaoRequest request) {
        Hotel hotel=lock(hotelId);
        var existing=ocupacoes.findById(request.reservaId());
        if (existing.isPresent()) {
            if (!existing.get().getHotel().getId().equals(hotelId) || existing.get().isCancelada())
                throw new ResponseStatusException(CONFLICT, "Reserva já utilizada para outra hospedagem");
            return HotelResponse.from(hotel);
        }
        if (!CityNames.same(hotel.getCidade(), request.cidadeDestino()))
            throw new ResponseStatusException(BAD_REQUEST, "Hotel deve estar no destino do voo");
        if (!hasRoom(hotel, request.chegada()))
            throw new ResponseStatusException(CONFLICT, "Não há quartos disponíveis neste hotel para as 3 diárias");
        ocupacoes.saveAndFlush(new Ocupacao(request.reservaId(), hotel, request.chegada()));
        return HotelResponse.from(hotel);
    }
    /** Cancelamento da reserva: libera o quarto e mantém o vínculo histórico. Idempotente. */
    public void releaseRoom(UUID reservaId) { ocupacoes.findById(reservaId).ifPresent(o -> o.setCancelada(true)); }
    /** Compensação quando a reserva não chegou a ser criada. Idempotente. */
    public void undoRoom(UUID reservaId) { ocupacoes.findById(reservaId).ifPresent(ocupacoes::delete); }
    private boolean hasRoom(Hotel hotel, Instant arrival) {
        var arrivals=ocupacoes.findOverlappingArrivals(hotel.getId(), arrival.minus(STAY), arrival.plus(STAY));
        // A ocupação só aumenta no início da nova estadia ou na chegada de outro hóspede.
        var checkpoints=new ArrayList<>(arrivals.stream().filter(a -> !a.isBefore(arrival)).toList());
        checkpoints.add(arrival);
        return checkpoints.stream().allMatch(at -> arrivals.stream()
            .filter(a -> !a.isAfter(at) && a.plus(STAY).isAfter(at)).count() < hotel.getQuartosTotais());
    }
    private Hotel find(UUID id) { return hotels.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Hotel não encontrado")); }
    private Hotel lock(UUID id) { return hotels.findLockedById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Hotel não encontrado")); }
}

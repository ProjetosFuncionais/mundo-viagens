package br.com.mundoviagens.reservas.domain;

import jakarta.persistence.*;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "cancelamentos")
public class Cancelamento {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable=false)
    private UUID userId;
    @OneToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="reserva_id", nullable=false, unique=true)
    private Reserva reserva;
    @Column(nullable=false)
    private Instant dataCancelamento;
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public Reserva getReserva() { return reserva; }
    public void setReserva(Reserva reserva) { this.reserva = reserva; }
    public Instant getDataCancelamento() { return dataCancelamento; }
    public void setDataCancelamento(Instant dataCancelamento) { this.dataCancelamento = dataCancelamento; }
}

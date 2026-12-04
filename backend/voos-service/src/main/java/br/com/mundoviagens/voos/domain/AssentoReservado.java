package br.com.mundoviagens.voos.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Assento ocupado por uma reserva do serviço de reservas (identificada por reservaId). */
@Entity
@Table(name="assentos_reservados")
public class AssentoReservado {
    @Id
    private UUID reservaId;
    @Column(nullable=false, length=40)
    private String flightId;
    @Column(nullable=false)
    private boolean cancelado;
    @Column(nullable=false)
    private Instant createdAt;
    protected AssentoReservado() {}
    public AssentoReservado(UUID reservaId, String flightId, Instant createdAt) {
        this.reservaId=reservaId; this.flightId=flightId; this.createdAt=createdAt;
    }
    public UUID getReservaId() { return reservaId; }
    public String getFlightId() { return flightId; }
    public boolean isCancelado() { return cancelado; }
    public void setCancelado(boolean cancelado) { this.cancelado = cancelado; }
}

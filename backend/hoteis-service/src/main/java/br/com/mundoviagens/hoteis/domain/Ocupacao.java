package br.com.mundoviagens.hoteis.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Quarto ocupado por 3 diárias a partir da chegada, por uma reserva do serviço de reservas. */
@Entity
@Table(name = "ocupacoes")
public class Ocupacao {
    @Id
    private UUID reservaId;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="hotel_id", nullable=false)
    private Hotel hotel;
    @Column(nullable=false)
    private Instant chegada;
    @Column(nullable=false)
    private boolean cancelada;
    protected Ocupacao() {}
    public Ocupacao(UUID reservaId, Hotel hotel, Instant chegada) { this.reservaId=reservaId; this.hotel=hotel; this.chegada=chegada; }
    public UUID getReservaId() { return reservaId; }
    public Hotel getHotel() { return hotel; }
    public Instant getChegada() { return chegada; }
    public boolean isCancelada() { return cancelada; }
    public void setCancelada(boolean cancelada) { this.cancelada = cancelada; }
}

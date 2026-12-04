package br.com.mundoviagens.reservas.domain;

import jakarta.persistence.*;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * userId e hotelId referenciam entidades de outros microsserviços, por isso são apenas identificadores.
 * O id é gerado antes de salvar, para identificar o assento e o quarto ocupados nos outros serviços.
 */
@Entity
@Table(name = "reservas")
public class Reserva {
    @Id
    private UUID id;
    @Column(nullable=false)
    private UUID userId;
    @Column(nullable=false, length=40)
    private String flightId;
    private UUID hotelId;
    @Embedded
    private FlightDetails flightDetails;
    @Embedded
    private HotelDetails hotelDetails;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=20)
    private PaymentMethod paymentMethod;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=30)
    private ReservaStatus status;
    @Column(nullable=false, precision=12, scale=2)
    private BigDecimal total;
    @Column(nullable=false)
    private Instant createdAt;
    @Column(nullable=false, precision=12, scale=2)
    private BigDecimal multa = BigDecimal.ZERO;
    @Column(length=50)
    private String ticketId;
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public String getFlightId() { return flightId; }
    public void setFlightId(String flightId) { this.flightId = flightId; }
    public UUID getHotelId() { return hotelId; }
    public void setHotelId(UUID hotelId) { this.hotelId = hotelId; }
    public FlightDetails getFlightDetails() { return flightDetails; }
    public void setFlightDetails(FlightDetails flightDetails) { this.flightDetails = flightDetails; }
    public HotelDetails getHotelDetails() { return hotelDetails; }
    public void setHotelDetails(HotelDetails hotelDetails) { this.hotelDetails = hotelDetails; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(PaymentMethod paymentMethod) { this.paymentMethod = paymentMethod; }
    public ReservaStatus getStatus() { return status; }
    public void setStatus(ReservaStatus status) { this.status = status; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public BigDecimal getMulta() { return multa; }
    public void setMulta(BigDecimal multa) { this.multa = multa; }
    public String getTicketId() { return ticketId; }
    public void setTicketId(String ticketId) { this.ticketId = ticketId; }
}

package br.com.mundoviagens.reservas.web;
import br.com.mundoviagens.reservas.domain.*;
import jakarta.validation.constraints.*;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;

public final class Dtos {
    private Dtos() {}
    public record ReservaRequest(@NotBlank @Size(max=40) String flightId, UUID hotelId, @NotNull PaymentMethod paymentMethod) {}
    public record ReservaResponse(UUID id, UUID userId, String flightId, UUID hotelId,
        FlightDetails flightDetails, HotelDetails hotelDetails, PaymentMethod paymentMethod,
        ReservaStatus status, BigDecimal total, Instant createdAt, BigDecimal multa, String ticketId) {
        public static ReservaResponse from(Reserva r) {
            return new ReservaResponse(r.getId(), r.getUserId(), r.getFlightId(), r.getHotelId(), r.getFlightDetails(), r.getHotelDetails(),
                r.getPaymentMethod(), r.getStatus(), r.getTotal(), r.getCreatedAt(), r.getMulta(), r.getTicketId());
        }
    }
}

package br.com.mundoviagens.voos.web;
import br.com.mundoviagens.voos.service.FlightService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

/** API consumida pelo serviço de reservas (protegida por INTERNAL_TOKEN). */
@RestController
@RequestMapping("/internal")
public class InternalFlightController {
    public record AssentoRequest(@NotNull UUID reservaId) {}
    private final FlightService flights;
    public InternalFlightController(FlightService flights) { this.flights=flights; }
    @PostMapping("/voos/{flightId}/assentos")
    public FlightService.Flight reserve(@PathVariable String flightId, @Valid @RequestBody AssentoRequest request) {
        return flights.reserveSeat(flightId, request.reservaId());
    }
    @PostMapping("/assentos/{reservaId}/cancelar") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable UUID reservaId) { flights.releaseSeat(reservaId); }
    @DeleteMapping("/assentos/{reservaId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void undo(@PathVariable UUID reservaId) { flights.undoSeat(reservaId); }
}

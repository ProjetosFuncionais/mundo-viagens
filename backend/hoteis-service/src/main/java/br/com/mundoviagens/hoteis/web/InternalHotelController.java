package br.com.mundoviagens.hoteis.web;
import br.com.mundoviagens.hoteis.service.HotelService;
import br.com.mundoviagens.hoteis.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

/** API consumida pelo serviço de reservas (protegida por INTERNAL_TOKEN). */
@RestController
@RequestMapping("/internal")
public class InternalHotelController {
    private final HotelService hotels;
    public InternalHotelController(HotelService hotels) { this.hotels=hotels; }
    @PostMapping("/hoteis/{hotelId}/ocupacoes")
    public HotelResponse reserve(@PathVariable UUID hotelId, @Valid @RequestBody OcupacaoRequest request) {
        return hotels.reserveRoom(hotelId, request);
    }
    @PostMapping("/ocupacoes/{reservaId}/cancelar") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable UUID reservaId) { hotels.releaseRoom(reservaId); }
    @DeleteMapping("/ocupacoes/{reservaId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void undo(@PathVariable UUID reservaId) { hotels.undoRoom(reservaId); }
}

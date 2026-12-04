package br.com.mundoviagens.voos.web;
import br.com.mundoviagens.voos.service.FlightService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/voos")
public class FlightController {
    private final FlightService flights;
    public FlightController(FlightService flights) { this.flights=flights; }
    @GetMapping
    public List<FlightService.Flight> search(@RequestParam(defaultValue="") String origem,
            @RequestParam(defaultValue="") String destino,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate data) {
        return flights.search(origem, destino, data);
    }
    @GetMapping("/{id}") public FlightService.Flight get(@PathVariable String id) { return flights.get(id); }
}

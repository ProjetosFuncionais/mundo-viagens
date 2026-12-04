package br.com.mundoviagens.hoteis.web;
import br.com.mundoviagens.hoteis.domain.Hotel;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class Dtos {
    private Dtos() {}
    public record HotelRequest(@NotBlank @Size(max=120) String nome, @NotBlank @Size(max=120) String cidade,
        @NotNull @DecimalMin("0.01") @Digits(integer=10, fraction=2) BigDecimal precoDiaria,
        @NotNull @Min(1) Integer quartosTotais) {}
    public record HotelResponse(UUID id, String nome, String cidade, BigDecimal precoDiaria, int quartosTotais) {
        public static HotelResponse from(Hotel h) {
            return new HotelResponse(h.getId(), h.getNome(), h.getCidade(), h.getPrecoDiaria(), h.getQuartosTotais());
        }
    }
    public record OcupacaoRequest(@NotNull UUID reservaId, @NotNull Instant chegada, @NotBlank String cidadeDestino) {}
}

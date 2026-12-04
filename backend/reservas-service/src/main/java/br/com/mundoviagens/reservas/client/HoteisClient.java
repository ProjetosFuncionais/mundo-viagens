package br.com.mundoviagens.reservas.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Consome o hoteis-service: ocupa, libera e desfaz quartos identificados pelo id da reserva. */
@Component
public class HoteisClient {
    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Hotel(UUID id, String nome, String cidade, BigDecimal precoDiaria, int quartosTotais) {}
    private final ServiceClient client;
    public HoteisClient(RestClient.Builder builder, ObjectMapper json,
                        @Value("${app.services.hoteis}") String baseUrl, @Value("${app.internal-token}") String internalToken) {
        this.client=new ServiceClient(builder, json, baseUrl, internalToken, "hotéis");
    }
    public Hotel reserveRoom(UUID hotelId, UUID reservaId, Instant chegada, String cidadeDestino) {
        return client.call(http -> http.post().uri("/internal/hoteis/{id}/ocupacoes", hotelId)
            .body(Map.of("reservaId", reservaId, "chegada", chegada, "cidadeDestino", cidadeDestino))
            .retrieve().body(Hotel.class));
    }
    public void releaseRoom(UUID reservaId) {
        client.call(http -> http.post().uri("/internal/ocupacoes/{id}/cancelar", reservaId).retrieve().toBodilessEntity());
    }
    public void undoRoom(UUID reservaId) {
        client.call(http -> http.delete().uri("/internal/ocupacoes/{id}", reservaId).retrieve().toBodilessEntity());
    }
}

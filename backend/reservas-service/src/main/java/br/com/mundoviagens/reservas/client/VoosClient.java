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

/** Consome o voos-service: ocupa, libera e desfaz assentos identificados pelo id da reserva. */
@Component
public class VoosClient {
    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Voo(String id, String origem, String destino, Instant dataPartida, Instant dataChegada,
                      BigDecimal preco, int assentosDisponiveis) {}
    private final ServiceClient client;
    public VoosClient(RestClient.Builder builder, ObjectMapper json,
                      @Value("${app.services.voos}") String baseUrl, @Value("${app.internal-token}") String internalToken) {
        this.client=new ServiceClient(builder, json, baseUrl, internalToken, "voos");
    }
    public Voo reserveSeat(String flightId, UUID reservaId) {
        return client.call(http -> http.post().uri("/internal/voos/{id}/assentos", flightId)
            .body(Map.of("reservaId", reservaId)).retrieve().body(Voo.class));
    }
    public void releaseSeat(UUID reservaId) {
        client.call(http -> http.post().uri("/internal/assentos/{id}/cancelar", reservaId).retrieve().toBodilessEntity());
    }
    public void undoSeat(UUID reservaId) {
        client.call(http -> http.delete().uri("/internal/assentos/{id}", reservaId).retrieve().toBodilessEntity());
    }
}

package br.com.mundoviagens.reservas.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.Map;
import java.util.UUID;

/** Consome o usuarios-service: role atual, situação de bloqueio e bloqueio após cancelamentos. */
@Component
public class UsuariosClient {
    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Usuario(UUID id, String role, boolean bloqueado) {}
    private final ServiceClient client;
    public UsuariosClient(RestClient.Builder builder, ObjectMapper json,
                          @Value("${app.services.usuarios}") String baseUrl, @Value("${app.internal-token}") String internalToken) {
        this.client=new ServiceClient(builder, json, baseUrl, internalToken, "usuários");
    }
    public Usuario get(UUID id) {
        return client.call(http -> http.get().uri("/internal/usuarios/{id}", id).retrieve().body(Usuario.class));
    }
    public void block(UUID id) {
        client.call(http -> http.put().uri("/internal/usuarios/{id}/bloqueio", id).body(Map.of("bloqueado", true)).retrieve().toBodilessEntity());
    }
}

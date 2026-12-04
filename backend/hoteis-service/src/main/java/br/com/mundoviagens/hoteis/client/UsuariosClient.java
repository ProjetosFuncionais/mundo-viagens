package br.com.mundoviagens.hoteis.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.UUID;

/** Consome o usuarios-service para obter a role atual de quem fez a requisição. */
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
}

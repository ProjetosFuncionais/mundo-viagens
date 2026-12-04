package br.com.mundoviagens.reservas;

import br.com.mundoviagens.reservas.client.UsuariosClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.*;

/** Verifica a comunicação HTTP real com outro serviço, sem simulação do cliente. */
class ServiceClientTest {
    HttpServer server;
    final AtomicReference<String> receivedToken=new AtomicReference<>();
    int status; String body;

    @BeforeEach void start() throws Exception {
        server=HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            receivedToken.set(exchange.getRequestHeaders().getFirst("X-Internal-Token"));
            byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }
    @AfterEach void stop() { server.stop(0); }
    UsuariosClient client(String url) { return new UsuariosClient(RestClient.builder(), new ObjectMapper(), url, "token-interno"); }
    UsuariosClient client() { return client("http://127.0.0.1:"+server.getAddress().getPort()); }

    @Test void sendsInternalTokenAndIgnoresExtraFields() {
        UUID id=UUID.randomUUID();
        status=200; body="{\"id\":\""+id+"\",\"nome\":\"Ana\",\"role\":\"DONA\",\"bloqueado\":true,\"cpf\":\"1\"}";
        var user=client().get(id);
        assertThat(user.role()).isEqualTo("DONA");
        assertThat(user.bloqueado()).isTrue();
        assertThat(receivedToken.get()).isEqualTo("token-interno");
    }
    @Test void businessErrorsKeepStatusAndMessage() {
        status=404; body="{\"message\":\"Usuário não encontrado\"}";
        assertThatThrownBy(() -> client().get(UUID.randomUUID())).isInstanceOfSatisfying(ResponseStatusException.class, ex -> {
            assertThat(ex.getStatusCode().value()).isEqualTo(404);
            assertThat(ex.getReason()).isEqualTo("Usuário não encontrado");
        });
    }
    @Test void serverAndAuthorizationFailuresBecome503() {
        for (int code : new int[]{500, 401, 403}) {
            status=code; body="{\"message\":\"detalhe interno\"}";
            assertThatThrownBy(() -> client().get(UUID.randomUUID())).isInstanceOfSatisfying(ResponseStatusException.class, ex -> {
                assertThat(ex.getStatusCode().value()).isEqualTo(503);
                assertThat(ex.getReason()).isEqualTo("Serviço de usuários indisponível. Tente novamente.");
            });
        }
    }
    @Test void unreachableServiceBecomes503() {
        int port=server.getAddress().getPort();
        server.stop(0);
        assertThatThrownBy(() -> client("http://127.0.0.1:"+port).get(UUID.randomUUID()))
            .isInstanceOfSatisfying(ResponseStatusException.class, ex -> assertThat(ex.getStatusCode().value()).isEqualTo(503));
    }
}

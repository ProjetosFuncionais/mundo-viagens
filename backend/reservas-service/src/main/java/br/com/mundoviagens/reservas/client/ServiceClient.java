package br.com.mundoviagens.reservas.client;

import br.com.mundoviagens.reservas.security.InternalToken;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.time.Duration;
import java.util.Set;
import java.util.function.Function;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

/**
 * Cliente HTTP para outro microsserviço. Envia o INTERNAL_TOKEN e traduz as respostas de erro:
 * 400, 404 e 409 são repassados ao navegador com a mesma mensagem; falhas de rede e demais erros viram 503.
 */
public class ServiceClient {
    private static final Set<Integer> FORWARDED=Set.of(400, 404, 409);
    private final RestClient http;
    private final ObjectMapper json;
    private final String unavailable;
    public ServiceClient(RestClient.Builder builder, ObjectMapper json, String baseUrl, String internalToken, String serviceName) {
        var factory=new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.json=json;
        this.unavailable="Serviço de "+serviceName+" indisponível. Tente novamente.";
        this.http=builder.baseUrl(baseUrl).requestFactory(factory).defaultHeader(InternalToken.HEADER, internalToken)
            .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> { throw translate(response); })
            .build();
    }
    public <T> T call(Function<RestClient, T> request) {
        try { return request.apply(http); }
        catch (ResourceAccessException ex) { throw new ResponseStatusException(SERVICE_UNAVAILABLE, unavailable, ex); }
    }
    private ResponseStatusException translate(ClientHttpResponse response) throws IOException {
        if (!FORWARDED.contains(response.getStatusCode().value())) return new ResponseStatusException(SERVICE_UNAVAILABLE, unavailable);
        String message;
        try { message=json.readTree(response.getBody()).path("message").asText(null); }
        catch (IOException ex) { message=null; }
        return new ResponseStatusException(response.getStatusCode(), message);
    }
}

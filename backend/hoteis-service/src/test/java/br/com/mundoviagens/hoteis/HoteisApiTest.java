package br.com.mundoviagens.hoteis;

import br.com.mundoviagens.hoteis.client.UsuariosClient;
import br.com.mundoviagens.hoteis.client.UsuariosClient.Usuario;
import br.com.mundoviagens.hoteis.repository.*;
import com.fasterxml.jackson.databind.*;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpStatus.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HoteisApiTest {
    static final String INTERNAL="test-only-internal-token-with-32-bytes";
    static final JwtEncoder ENCODER=new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(
        "test-only-secret-with-at-least-32-bytes-long".getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired HotelRepository hotels;
    @Autowired OcupacaoRepository ocupacoes;
    @MockitoBean UsuariosClient usuarios;
    /** Roles atuais no usuarios-service simulado. */
    final Map<UUID, String> roles=new HashMap<>();
    Instant arrival;

    @BeforeEach void setup() {
        ocupacoes.deleteAll(); hotels.deleteAll(); roles.clear();
        arrival=Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofDays(7));
        when(usuarios.get(any())).thenAnswer(call -> {
            UUID id=call.getArgument(0);
            if (!roles.containsKey(id)) throw new ResponseStatusException(NOT_FOUND, "Usuário não encontrado");
            return new Usuario(id, roles.get(id), false);
        });
    }
    record Account(UUID id, String token) {}
    Account account(String role) {
        UUID id=UUID.randomUUID(); roles.put(id, role);
        Instant now=Instant.now();
        var claims=JwtClaimsSet.builder().issuer("mundo-viagens").subject(id.toString()).issuedAt(now).expiresAt(now.plusSeconds(3600)).build();
        return new Account(id, ENCODER.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue());
    }
    ResultActions send(MockHttpServletRequestBuilder request, Account account, Object body) throws Exception {
        if (account != null) request.header("Authorization", "Bearer "+account.token());
        if (body != null) request.contentType("application/json").content(json.writeValueAsBytes(body));
        return mvc.perform(request);
    }
    JsonNode read(ResultActions result) throws Exception { return json.readTree(result.andReturn().getResponse().getContentAsString()); }
    Map<String, Object> hotelInput(String name, String city, double price, int rooms) {
        return Map.of("nome", name, "cidade", city, "precoDiaria", price, "quartosTotais", rooms);
    }
    UUID createHotel(String name, String city, int rooms) throws Exception {
        return UUID.fromString(read(send(post("/api/hoteis"), account("DONA"), hotelInput(name, city, 100, rooms))
            .andExpect(status().isCreated())).get("id").asText());
    }
    ResultActions occupy(UUID hotel, UUID reserva, Instant chegada, String destino) throws Exception {
        return mvc.perform(post("/internal/hoteis/"+hotel+"/ocupacoes").header("X-Internal-Token", INTERNAL)
            .contentType("application/json").content(json.writeValueAsBytes(Map.of("reservaId", reserva, "chegada", chegada, "cidadeDestino", destino))));
    }

    @Test void hotelCrudAndPermissions() throws Exception {
        Account client=account("CLIENTE"), admin=account("DONA");
        var data=hotelInput("Hotel Rio", "Rio de Janeiro (GIG)", 100, 10);
        send(post("/api/hoteis"), null, data).andExpect(status().isUnauthorized());
        send(post("/api/hoteis"), client, data).andExpect(status().isForbidden());
        JsonNode hotel=read(send(post("/api/hoteis"), admin, data).andExpect(status().isCreated()));
        String path="/api/hoteis/"+hotel.get("id").asText();
        send(get(path), null, null).andExpect(status().isOk());
        send(put(path), client, data).andExpect(status().isForbidden());
        send(delete(path), client, null).andExpect(status().isForbidden());
        send(put(path), admin, hotelInput("Novo nome", "Rio de Janeiro (GIG)", 120, 10)).andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Novo nome"));
        send(post("/api/hoteis"), admin, hotelInput("Hotel", "Rio", -1, 10)).andExpect(status().isBadRequest());
        send(delete(path), admin, null).andExpect(status().isNoContent());
        send(get(path), null, null).andExpect(status().isNotFound());
    }
    @ParameterizedTest @ValueSource(strings={"ATENDENTE", "GERENTE", "DONA"})
    void staffRolesCanManageAndRoleChangesAreImmediate(String role) throws Exception {
        Account staff=account(role);
        send(post("/api/hoteis"), staff, hotelInput("Hotel", "Rio", 100, 10)).andExpect(status().isCreated());
        roles.put(staff.id(), "CLIENTE");
        send(post("/api/hoteis"), staff, hotelInput("Hotel", "Rio", 100, 10)).andExpect(status().isForbidden());
    }
    @Test void unknownUserOrUnavailableUserServiceIsReported() throws Exception {
        Account staff=account("DONA");
        roles.remove(staff.id());
        send(post("/api/hoteis"), staff, hotelInput("Hotel", "Rio", 100, 10)).andExpect(status().isUnauthorized());
        doThrow(new ResponseStatusException(SERVICE_UNAVAILABLE, "Serviço de usuários indisponível. Tente novamente.")).when(usuarios).get(any());
        send(post("/api/hoteis"), staff, hotelInput("Hotel", "Rio", 100, 10)).andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.message").value("Serviço de usuários indisponível. Tente novamente."));
        send(get("/api/hoteis"), null, null).andExpect(status().isOk());
        assertThat(hotels.count()).isZero();
    }
    @Test void hotelCityAcceptsAirportSuffixAndAccents() throws Exception {
        createHotel("Hotel Rio", "Rio de Janeiro", 10);
        send(get("/api/hoteis").param("cidade", "Rio de Janeiro (GIG)"), null, null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        createHotel("Hotel São Paulo", "São Paulo", 10);
        send(get("/api/hoteis").param("cidade", "sao paulo (GRU)"), null, null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }
    @Test void occupancyIsIdempotentChecksCityAndBlocksDeletion() throws Exception {
        UUID hotel=createHotel("Hotel Rio", "Rio de Janeiro", 10), reserva=UUID.randomUUID();
        occupy(hotel, reserva, arrival, "Miami (MIA)").andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Hotel deve estar no destino do voo"));
        occupy(UUID.randomUUID(), reserva, arrival, "Rio de Janeiro (GIG)").andExpect(status().isNotFound());
        occupy(hotel, reserva, arrival, "Rio de Janeiro (GIG)").andExpect(status().isOk())
            .andExpect(jsonPath("$.nome").value("Hotel Rio")).andExpect(jsonPath("$.precoDiaria").value(100.0));
        occupy(hotel, reserva, arrival, "Rio de Janeiro (GIG)").andExpect(status().isOk());
        assertThat(ocupacoes.count()).isEqualTo(1);
        send(delete("/api/hoteis/"+hotel), account("DONA"), null).andExpect(status().isConflict());
        mvc.perform(post("/internal/ocupacoes/"+reserva+"/cancelar").header("X-Internal-Token", INTERNAL)).andExpect(status().isNoContent());
        // Uma reserva cancelada continua vinculada ao hotel, como no histórico de reservas.
        send(delete("/api/hoteis/"+hotel), account("DONA"), null).andExpect(status().isConflict());
        UUID other=createHotel("Hotel Rio 2", "Rio de Janeiro", 10), failed=UUID.randomUUID();
        occupy(other, failed, arrival, "Rio de Janeiro (GIG)").andExpect(status().isOk());
        mvc.perform(delete("/internal/ocupacoes/"+failed).header("X-Internal-Token", INTERNAL)).andExpect(status().isNoContent());
        send(delete("/api/hoteis/"+other), account("DONA"), null).andExpect(status().isNoContent());
    }
    @Test void hotelCapacityChecksOverlappingDatesAndCancellationReleasesRoom() throws Exception {
        UUID hotel=createHotel("Hotel Rio", "Rio de Janeiro", 1), first=UUID.randomUUID();
        occupy(hotel, first, arrival, "Rio de Janeiro").andExpect(status().isOk());
        occupy(hotel, UUID.randomUUID(), arrival.plus(Duration.ofDays(2)), "Rio de Janeiro").andExpect(status().isConflict());
        occupy(hotel, UUID.randomUUID(), arrival.plus(Duration.ofDays(3)), "Rio de Janeiro").andExpect(status().isOk());
        mvc.perform(post("/internal/ocupacoes/"+first+"/cancelar").header("X-Internal-Token", INTERNAL)).andExpect(status().isNoContent());
        occupy(hotel, UUID.randomUUID(), arrival, "Rio de Janeiro").andExpect(status().isOk());
    }
    @Test void consecutiveStaysDoNotIncorrectlyExhaustTwoRooms() throws Exception {
        UUID hotel=createHotel("Hotel Rio", "Rio de Janeiro", 2);
        occupy(hotel, UUID.randomUUID(), arrival.minus(Duration.ofDays(2)), "Rio de Janeiro").andExpect(status().isOk());
        occupy(hotel, UUID.randomUUID(), arrival.plus(Duration.ofDays(1)), "Rio de Janeiro").andExpect(status().isOk());
        occupy(hotel, UUID.randomUUID(), arrival, "Rio de Janeiro").andExpect(status().isOk());
        occupy(hotel, UUID.randomUUID(), arrival, "Rio de Janeiro").andExpect(status().isConflict());
    }
    @Test void internalApiRequiresServiceToken() throws Exception {
        UUID hotel=createHotel("Hotel Rio", "Rio de Janeiro", 1);
        mvc.perform(post("/internal/hoteis/"+hotel+"/ocupacoes").contentType("application/json")
            .content(json.writeValueAsBytes(Map.of("reservaId", UUID.randomUUID(), "chegada", arrival, "cidadeDestino", "Rio"))))
            .andExpect(status().isUnauthorized());
        send(post("/internal/ocupacoes/"+UUID.randomUUID()+"/cancelar"), account("DONA"), null).andExpect(status().isForbidden());
        assertThat(ocupacoes.count()).isZero();
    }
    @Test void corsAllowsConfiguredFrontendOnly() throws Exception {
        mvc.perform(options("/api/hoteis").header("Origin", "http://localhost:3000")
            .header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "Authorization,Content-Type"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mvc.perform(options("/api/hoteis").header("Origin", "https://untrusted.example")
            .header("Access-Control-Request-Method", "POST")).andExpect(status().isForbidden());
    }
}

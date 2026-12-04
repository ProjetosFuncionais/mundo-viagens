package br.com.mundoviagens.usuarios;

import br.com.mundoviagens.usuarios.domain.*;
import br.com.mundoviagens.usuarios.repository.UserRepository;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UsuariosApiTest {
    static final String INTERNAL="test-only-internal-token-with-32-bytes";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired JwtEncoder encoder;
    @MockitoBean Clock clock;
    Instant now;

    @BeforeEach void setup() {
        users.deleteAll();
        now=Instant.now().truncatedTo(ChronoUnit.SECONDS);
        when(clock.instant()).thenReturn(now);
    }
    record Account(UUID id, String token) {}
    Account register(int number) throws Exception {
        var response=read(send(post("/api/auth/register"), null, Map.of("nome", "Cliente " + number,
            "cpf", String.format("%011d", number), "email", "cliente"+number+"@example.com", "password", "Senha123!"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.user.password").doesNotExist()));
        return new Account(UUID.fromString(response.at("/user/id").asText()), response.get("token").asText());
    }
    Account withRole(int number, Role role) throws Exception {
        Account account=register(number);
        User user=users.findById(account.id()).orElseThrow(); user.setRole(role); users.save(user);
        return account;
    }
    ResultActions send(MockHttpServletRequestBuilder request, Account account, Object body) throws Exception {
        if (account != null) request.header("Authorization", "Bearer "+account.token());
        if (body != null) request.contentType("application/json").content(json.writeValueAsBytes(body));
        return mvc.perform(request);
    }
    JsonNode read(ResultActions result) throws Exception { return json.readTree(result.andReturn().getResponse().getContentAsString()); }

    @Test void registrationLoginAndJwtValidation() throws Exception {
        Account account=register(1);
        assertThat(users.findById(account.id()).orElseThrow().getPassword()).startsWith("$2").isNotEqualTo("Senha123!");
        send(get("/api/auth/me"), account, null).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("CLIENTE"));
        send(post("/api/auth/login"), null, Map.of("email", "CLIENTE1@example.com", "password", "Senha123!"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.token").isString());
        send(post("/api/auth/login"), null, Map.of("email", "cliente1@example.com", "password", "errada123"))
            .andExpect(status().isUnauthorized());
        send(get("/api/auth/me"), null, null).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer "+account.token()+"invalid")).andExpect(status().isUnauthorized());
        var claims=JwtClaimsSet.builder().issuer("mundo-viagens").subject(account.id().toString())
            .issuedAt(now.minusSeconds(7200)).expiresAt(now.minusSeconds(3600)).build();
        String expired=encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer "+expired)).andExpect(status().isUnauthorized());
    }
    @Test void duplicateAndInvalidRegistrationCannotEscalatePrivileges() throws Exception {
        register(1);
        send(post("/api/auth/register"), null, Map.of("nome", "Outro", "cpf", "00000000002", "email", "CLIENTE1@example.com", "password", "Senha123!"))
            .andExpect(status().isConflict());
        send(post("/api/auth/register"), null, Map.of("nome", "Outro", "cpf", "00000000001", "email", "outro@example.com", "password", "Senha123!"))
            .andExpect(status().isConflict());
        send(post("/api/auth/register"), null, Map.of("nome", "Outro", "cpf", "00000000002", "email", "outro@example.com", "password", "Senha123!", "role", "DONA"))
            .andExpect(status().isBadRequest());
        send(post("/api/auth/register"), null, Map.of("nome", "", "cpf", "12", "email", "invalid", "password", "123"))
            .andExpect(status().isBadRequest());
    }
    @Test void multibytePasswordsOverBcryptLimitReturnClientErrors() throws Exception {
        send(post("/api/auth/register"), null, Map.of("nome", "Cliente", "cpf", "00000000001", "email", "cliente@example.com", "password", "á".repeat(40)))
            .andExpect(status().isBadRequest());
        send(post("/api/auth/login"), null, Map.of("email", "cliente@example.com", "password", "á".repeat(40)))
            .andExpect(status().isUnauthorized());
    }
    @ParameterizedTest @EnumSource(value=Role.class, names={"ATENDENTE", "GERENTE", "DONA"})
    void staffRolesManageCustomersAndRoleChangesAreImmediate(Role role) throws Exception {
        Account client=register(1), staff=withRole(2, role);
        send(get("/api/clientes"), staff, null).andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].password").doesNotExist());
        send(patch("/api/clientes/"+client.id()+"/bloqueio"), staff, Map.of("bloqueado", true))
            .andExpect(status().isOk()).andExpect(jsonPath("$.bloqueado").value(true));
        send(patch("/api/clientes/"+staff.id()+"/bloqueio"), staff, Map.of("bloqueado", true)).andExpect(status().isBadRequest());
        User user=users.findById(staff.id()).orElseThrow(); user.setRole(Role.CLIENTE); users.save(user);
        send(get("/api/clientes"), staff, null).andExpect(status().isForbidden());
        send(patch("/api/clientes/"+client.id()+"/bloqueio"), client, Map.of("bloqueado", false)).andExpect(status().isForbidden());
    }
    @Test void internalApiRequiresServiceTokenAndIsUsedByOtherServices() throws Exception {
        Account client=register(1);
        String path="/internal/usuarios/"+client.id();
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", "Bearer "+client.token())).andExpect(status().isForbidden());
        mvc.perform(get(path).header("X-Internal-Token", "wrong-token")).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("X-Internal-Token", INTERNAL)).andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("CLIENTE")).andExpect(jsonPath("$.bloqueado").value(false))
            .andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(get("/internal/usuarios/"+UUID.randomUUID()).header("X-Internal-Token", INTERNAL)).andExpect(status().isNotFound());
        mvc.perform(put(path+"/bloqueio").header("X-Internal-Token", INTERNAL).contentType("application/json").content("{\"bloqueado\":true}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.bloqueado").value(true));
        send(get("/api/auth/me"), client, null).andExpect(jsonPath("$.bloqueado").value(true));
    }
    @Test void corsAllowsConfiguredFrontendOnly() throws Exception {
        mvc.perform(options("/api/auth/login").header("Origin", "http://localhost:3000")
            .header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "Content-Type"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mvc.perform(options("/api/auth/login").header("Origin", "https://untrusted.example")
            .header("Access-Control-Request-Method", "POST")).andExpect(status().isForbidden());
    }
}

package br.com.mundoviagens.reservas;

import br.com.mundoviagens.reservas.client.*;
import br.com.mundoviagens.reservas.domain.*;
import br.com.mundoviagens.reservas.repository.*;
import br.com.mundoviagens.reservas.service.ReservaService;
import br.com.mundoviagens.reservas.web.Dtos.*;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpStatus.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Os serviços de usuários, voos e hotéis são simulados; a comunicação HTTP real é coberta em ServiceClientTest e no teste e2e. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReservasApiTest {
    static final ZoneId ZONE=ZoneId.of("America/Sao_Paulo");
    static final JwtEncoder ENCODER=new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(
        "test-only-secret-with-at-least-32-bytes-long".getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ReservaRepository reservas;
    @Autowired CancelamentoRepository cancelamentos;
    @Autowired ReservaService reservaService;
    @Autowired PlatformTransactionManager txManager;
    @MockitoBean Clock clock;
    @MockitoBean UsuariosClient usuarios;
    @MockitoBean VoosClient voos;
    @MockitoBean HoteisClient hoteis;
    final Map<UUID, String> roles=new ConcurrentHashMap<>();
    final Set<UUID> blocked=ConcurrentHashMap.newKeySet();
    final Map<UUID, HoteisClient.Hotel> hotelCatalog=new ConcurrentHashMap<>();
    Instant now;
    String flightId;

    @BeforeEach void setup() {
        cancelamentos.deleteAll(); reservas.deleteAll();
        roles.clear(); blocked.clear(); hotelCatalog.clear();
        now=Instant.now().truncatedTo(ChronoUnit.SECONDS);
        when(clock.instant()).thenReturn(now);
        flightId="FL-001_"+now.atZone(ZONE).toLocalDate().plusDays(7);
        when(usuarios.get(any())).thenAnswer(call -> {
            UUID id=call.getArgument(0);
            if (!roles.containsKey(id)) throw new ResponseStatusException(NOT_FOUND, "Usuário não encontrado");
            return new UsuariosClient.Usuario(id, roles.get(id), blocked.contains(id));
        });
        doAnswer(call -> blocked.add(call.getArgument(0))).when(usuarios).block(any());
        when(voos.reserveSeat(anyString(), any())).thenAnswer(call -> {
            String id=call.getArgument(0);
            Instant departure=LocalDate.parse(id.substring(7)).atTime(10, 0).atZone(ZONE).toInstant();
            if (!departure.isAfter(now)) throw new ResponseStatusException(CONFLICT, "Este voo já partiu");
            return new VoosClient.Voo(id, "São Paulo (GRU)", "Rio de Janeiro (GIG)", departure, departure.plusSeconds(3600), new BigDecimal("350.00"), 120);
        });
        when(hoteis.reserveRoom(any(), any(), any(), anyString())).thenAnswer(call -> {
            var hotel=hotelCatalog.get((UUID) call.getArgument(0));
            if (hotel == null) throw new ResponseStatusException(NOT_FOUND, "Hotel não encontrado");
            if (!call.getArgument(3, String.class).startsWith(hotel.cidade())) throw new ResponseStatusException(BAD_REQUEST, "Hotel deve estar no destino do voo");
            return hotel;
        });
    }
    record Account(UUID id, String token) {}
    Account account(String role) {
        UUID id=UUID.randomUUID(); roles.put(id, role);
        var claims=JwtClaimsSet.builder().issuer("mundo-viagens").subject(id.toString()).issuedAt(now).expiresAt(now.plusSeconds(3600)).build();
        return new Account(id, ENCODER.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue());
    }
    UUID hotel(String city) {
        UUID id=UUID.randomUUID();
        hotelCatalog.put(id, new HoteisClient.Hotel(id, "Hotel Rio", city, new BigDecimal("100.00"), 10));
        return id;
    }
    ResultActions send(MockHttpServletRequestBuilder request, Account account, Object body) throws Exception {
        if (account != null) request.header("Authorization", "Bearer "+account.token());
        if (body != null) request.contentType("application/json").content(json.writeValueAsBytes(body));
        return mvc.perform(request);
    }
    JsonNode read(ResultActions result) throws Exception { return json.readTree(result.andReturn().getResponse().getContentAsString()); }
    JsonNode book(Account account, String method, UUID hotelId) throws Exception {
        return read(send(post("/api/reservas"), account, new ReservaRequest(flightId, hotelId, PaymentMethod.valueOf(method)))
            .andExpect(status().isCreated()));
    }
    UUID id(JsonNode node) { return UUID.fromString(node.get("id").asText()); }
    void departure(UUID id, Instant departure) {
        new TransactionTemplate(txManager).executeWithoutResult(s -> reservas.findById(id).orElseThrow().getFlightDetails().setDataPartida(departure));
    }

    @Test void bookingUsesPricesFromOtherServicesAndPreservesHotelSnapshot() throws Exception {
        Account client=account("CLIENTE");
        UUID hotel=hotel("Rio de Janeiro");
        JsonNode booking=book(client, "cartao", hotel);
        assertThat(booking.get("total").decimalValue()).isEqualByComparingTo("650.00");
        assertThat(booking.get("status").asText()).isEqualTo("confirmada");
        assertThat(booking.get("ticketId").asText()).startsWith("TKT-");
        assertThat(booking.get("hotelId").asText()).isEqualTo(hotel.toString());
        verify(voos).reserveSeat(flightId, id(booking));
        verify(hoteis).reserveRoom(eq(hotel), eq(id(booking)), any(), eq("Rio de Janeiro (GIG)"));
        send(post("/api/reservas"), client, Map.of("flightId", flightId, "paymentMethod", "cartao", "total", 1)).andExpect(status().isBadRequest());
        hotelCatalog.put(hotel, new HoteisClient.Hotel(hotel, "Renomeado", "Rio de Janeiro", new BigDecimal("999.00"), 10));
        send(get("/api/reservas/minhas"), client, null).andExpect(jsonPath("$[0].hotelDetails.nome").value("Hotel Rio"))
            .andExpect(jsonPath("$[0].total").value(650));
    }
    @Test void paymentRequiresAdminAndCancellationCannotBeReconfirmed() throws Exception {
        Account client=account("CLIENTE"), admin=account("DONA");
        JsonNode booking=book(client, "boleto", null); String path="/api/reservas/"+id(booking);
        assertThat(booking.get("status").asText()).isEqualTo("pendente_pagamento");
        send(post(path+"/confirmar-pagamento"), client, null).andExpect(status().isForbidden());
        JsonNode confirmed=read(send(post(path+"/confirmar-pagamento"), admin, null).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("confirmada")));
        send(post(path+"/confirmar-pagamento"), admin, null).andExpect(jsonPath("$.ticketId").value(confirmed.get("ticketId").asText()));
        send(post(path+"/cancelar"), client, null).andExpect(status().isOk()).andExpect(jsonPath("$.ticketId").isEmpty());
        send(post(path+"/confirmar-pagamento"), admin, null).andExpect(status().isConflict());
    }
    @Test void usersOnlySeeAndCancelTheirOwnBookings() throws Exception {
        Account first=account("CLIENTE"), second=account("CLIENTE");
        JsonNode booking=book(first, "cartao", null);
        send(get("/api/reservas/minhas"), second, null).andExpect(jsonPath("$.length()").value(0));
        send(get("/api/reservas"), first, null).andExpect(status().isForbidden());
        send(post("/api/reservas/"+id(booking)+"/cancelar"), second, null).andExpect(status().isForbidden());
        assertThat(cancelamentos.count()).isZero();
        send(post("/api/reservas"), second, Map.of("flightId", flightId, "paymentMethod", "cartao", "userId", first.id())).andExpect(status().isBadRequest());
        send(get("/api/reservas/minhas"), null, null).andExpect(status().isUnauthorized());
    }
    @ParameterizedTest @ValueSource(strings={"ATENDENTE", "GERENTE", "DONA"})
    void staffRolesCanManageAndRoleChangesAreImmediate(String role) throws Exception {
        Account staff=account(role), client=account("CLIENTE");
        UUID booking=id(book(client, "boleto", null));
        send(get("/api/reservas"), staff, null).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        send(post("/api/reservas/"+booking+"/cancelar"), staff, null).andExpect(status().isOk());
        roles.put(staff.id(), "CLIENTE");
        send(get("/api/reservas"), staff, null).andExpect(status().isForbidden());
    }
    @Test void cancellationChargesTwentyPercentStrictlyUnder48HoursAndReleasesCapacity() throws Exception {
        Account client=account("CLIENTE");
        UUID atBoundary=id(book(client, "cartao", null));
        UUID belowBoundary=id(book(client, "cartao", hotel("Rio de Janeiro")));
        departure(atBoundary, now.plus(Duration.ofHours(48)));
        departure(belowBoundary, now.plus(Duration.ofHours(48)).minusSeconds(1));
        send(post("/api/reservas/"+atBoundary+"/cancelar"), client, null).andExpect(status().isOk()).andExpect(jsonPath("$.multa").value(0));
        send(post("/api/reservas/"+belowBoundary+"/cancelar"), client, null).andExpect(status().isOk()).andExpect(jsonPath("$.multa").value(130));
        send(post("/api/reservas/"+belowBoundary+"/cancelar"), client, null).andExpect(status().isOk()).andExpect(jsonPath("$.multa").value(130));
        assertThat(cancelamentos.count()).isEqualTo(2);
        verify(voos).releaseSeat(atBoundary);
        verify(voos).releaseSeat(belowBoundary);
        verify(hoteis, never()).releaseRoom(atBoundary);
        verify(hoteis).releaseRoom(belowBoundary);
    }
    @Test void thirdRecentCancellationBlocksNewBookingsButKeepsHistoryAndCanBeUnblocked() throws Exception {
        Account client=account("CLIENTE");
        for (int i=0; i<3; i++) {
            UUID booking=id(book(client, "boleto", null));
            send(post("/api/reservas/"+booking+"/cancelar"), client, null).andExpect(status().isOk());
        }
        verify(usuarios, times(1)).block(client.id());
        send(post("/api/reservas"), client, new ReservaRequest(flightId, null, PaymentMethod.boleto)).andExpect(status().isForbidden())
            .andExpect(jsonPath("$.message").value("Conta bloqueada para novas reservas"));
        send(get("/api/reservas/minhas"), client, null).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        blocked.remove(client.id());
        book(client, "boleto", null);
    }
    @Test void cancellationExactly30DaysAgoIsExcluded() throws Exception {
        Account client=account("CLIENTE");
        UUID old=id(book(client, "cartao", null));
        send(post("/api/reservas/"+old+"/cancelar"), client, null).andExpect(status().isOk());
        Cancelamento log=cancelamentos.findAll().getFirst(); log.setDataCancelamento(now.minus(Duration.ofDays(30))); cancelamentos.save(log);
        for (int i=0; i<2; i++) {
            UUID booking=id(book(client, "cartao", null));
            send(post("/api/reservas/"+booking+"/cancelar"), client, null).andExpect(status().isOk());
        }
        assertThat(blocked).isEmpty();
        UUID third=id(book(client, "cartao", null));
        send(post("/api/reservas/"+third+"/cancelar"), client, null).andExpect(status().isOk());
        assertThat(blocked).containsExactly(client.id());
    }
    @Test void concurrentCancellationsCountOnceAndStillBlockAtThree() throws Exception {
        Account client=account("CLIENTE");
        List<UUID> ids=new ArrayList<>();
        for (int i=0; i<3; i++) ids.add(id(book(client, "cartao", null)));
        CountDownLatch start=new CountDownLatch(1);
        try (ExecutorService executor=Executors.newFixedThreadPool(4)) {
            List<Future<ReservaResponse>> futures=new ArrayList<>();
            for (UUID id : List.of(ids.get(0), ids.get(0), ids.get(1), ids.get(2))) {
                futures.add(executor.submit(() -> { start.await(); return reservaService.cancel(id, client.id(), false); }));
            }
            start.countDown();
            for (Future<ReservaResponse> future : futures) assertThat(future.get(10, TimeUnit.SECONDS).status()).isEqualTo(ReservaStatus.cancelada);
        }
        assertThat(cancelamentos.count()).isEqualTo(3);
        assertThat(blocked).containsExactly(client.id());
    }
    @Test void pastDeparturesAndIncompatibleHotelsAreRejected() throws Exception {
        Account client=account("CLIENTE"), admin=account("DONA");
        UUID miami=hotel("Miami");
        send(post("/api/reservas"), client, new ReservaRequest(flightId, miami, PaymentMethod.cartao)).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Hotel deve estar no destino do voo"));
        send(post("/api/reservas"), client, new ReservaRequest("FL-001_2000-01-01", null, PaymentMethod.cartao)).andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Este voo já partiu"));
        UUID booking=id(book(client, "boleto", null)); departure(booking, now);
        send(post("/api/reservas/"+booking+"/cancelar"), client, null).andExpect(status().isConflict());
        send(post("/api/reservas/"+booking+"/confirmar-pagamento"), admin, null).andExpect(status().isConflict());
        assertThat(cancelamentos.count()).isZero();
        assertThat(reservas.count()).isEqualTo(1);
    }
    @Test void failedStepsAreCompensatedInTheOtherServices() throws Exception {
        Account client=account("CLIENTE");
        UUID hotel=hotel("Rio de Janeiro");
        doThrow(new ResponseStatusException(CONFLICT, "Não há quartos disponíveis neste hotel para as 3 diárias"))
            .when(hoteis).reserveRoom(eq(hotel), any(), any(), anyString());
        send(post("/api/reservas"), client, new ReservaRequest(flightId, hotel, PaymentMethod.cartao)).andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Não há quartos disponíveis neste hotel para as 3 diárias"));
        var seat=org.mockito.ArgumentCaptor.forClass(UUID.class);
        verify(voos).reserveSeat(eq(flightId), seat.capture());
        verify(voos).undoSeat(seat.getValue());
        verify(hoteis).undoRoom(seat.getValue());
        assertThat(reservas.count()).isZero();

        // Falha ao desfazer não esconde o erro original.
        doThrow(new ResponseStatusException(SERVICE_UNAVAILABLE, "Serviço de voos indisponível. Tente novamente.")).when(voos).undoSeat(any());
        send(post("/api/reservas"), client, new ReservaRequest(flightId, hotel, PaymentMethod.cartao)).andExpect(status().isConflict());
    }
    @Test void unavailableServicesReturn503WithoutPartialBookings() throws Exception {
        Account client=account("CLIENTE");
        doThrow(new ResponseStatusException(SERVICE_UNAVAILABLE, "Serviço de voos indisponível. Tente novamente."))
            .when(voos).reserveSeat(anyString(), any());
        send(post("/api/reservas"), client, new ReservaRequest(flightId, null, PaymentMethod.cartao)).andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.message").value("Serviço de voos indisponível. Tente novamente."));
        verify(voos).undoSeat(any());
        assertThat(reservas.count()).isZero();

        reset(voos);
        when(voos.reserveSeat(anyString(), any())).thenReturn(new VoosClient.Voo(flightId, "São Paulo (GRU)", "Rio de Janeiro (GIG)",
            now.plus(Duration.ofDays(7)), now.plus(Duration.ofDays(7)).plusSeconds(3600), new BigDecimal("350.00"), 120));
        UUID booking=id(book(client, "cartao", null));
        doThrow(new ResponseStatusException(SERVICE_UNAVAILABLE, "Serviço de voos indisponível. Tente novamente.")).when(voos).releaseSeat(any());
        send(post("/api/reservas/"+booking+"/cancelar"), client, null).andExpect(status().isServiceUnavailable());
        assertThat(cancelamentos.count()).isZero();
        assertThat(reservas.findById(booking).orElseThrow().getStatus()).isEqualTo(ReservaStatus.confirmada);

        doThrow(new ResponseStatusException(SERVICE_UNAVAILABLE, "Serviço de usuários indisponível. Tente novamente.")).when(usuarios).get(any());
        send(get("/api/reservas/minhas"), client, null).andExpect(status().isServiceUnavailable());
    }
    @Test void corsAllowsConfiguredFrontendOnly() throws Exception {
        mvc.perform(options("/api/reservas").header("Origin", "http://localhost:3000")
            .header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "Authorization,Content-Type"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mvc.perform(options("/api/reservas").header("Origin", "https://untrusted.example")
            .header("Access-Control-Request-Method", "POST")).andExpect(status().isForbidden());
    }
}

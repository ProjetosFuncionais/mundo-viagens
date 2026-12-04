package br.com.mundoviagens.voos;

import br.com.mundoviagens.voos.repository.AssentoRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VoosApiTest {
    static final String INTERNAL="test-only-internal-token-with-32-bytes";
    static final ZoneId ZONE=ZoneId.of("America/Sao_Paulo");
    @Autowired MockMvc mvc;
    @Autowired AssentoRepository assentos;
    @MockitoBean Clock clock;
    Instant now;
    String flightId;

    @BeforeEach void setup() {
        assentos.deleteAll();
        now=Instant.now().truncatedTo(ChronoUnit.SECONDS);
        when(clock.instant()).thenReturn(now);
        when(clock.withZone(ZONE)).thenReturn(Clock.fixed(now, ZONE));
        flightId="FL-001_"+now.atZone(ZONE).toLocalDate().plusDays(7);
    }
    ResultActions reserve(String flight, UUID reservaId) throws Exception {
        return mvc.perform(post("/internal/voos/"+flight+"/assentos").header("X-Internal-Token", INTERNAL)
            .contentType("application/json").content("{\"reservaId\":\""+reservaId+"\"}"));
    }
    ResultActions internal(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("X-Internal-Token", INTERNAL));
    }

    @Test void flightsFilterByOriginDestinationAndDate() throws Exception {
        String date=flightId.substring(7);
        mvc.perform(get("/api/voos").param("origem", "sao paulo").param("destino", "rio").param("data", date))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(flightId));
        mvc.perform(get("/api/voos").param("data", "2000-01-01")).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/voos").param("data", "invalid")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/voos/invalid")).andExpect(status().isNotFound());
        mvc.perform(get("/api/voos")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(4));
    }
    @Test void seatsAreReservedIdempotentlyAndReleasedOnCancellation() throws Exception {
        UUID reserva=UUID.randomUUID();
        reserve(flightId, reserva).andExpect(status().isOk())
            .andExpect(jsonPath("$.preco").value(350.0)).andExpect(jsonPath("$.assentosDisponiveis").value(120));
        reserve(flightId, reserva).andExpect(status().isOk());
        mvc.perform(get("/api/voos/"+flightId)).andExpect(jsonPath("$.assentosDisponiveis").value(119));
        reserve("FL-002_"+flightId.substring(7), reserva).andExpect(status().isConflict());
        internal(post("/internal/assentos/"+reserva+"/cancelar")).andExpect(status().isNoContent());
        internal(post("/internal/assentos/"+reserva+"/cancelar")).andExpect(status().isNoContent());
        mvc.perform(get("/api/voos/"+flightId)).andExpect(jsonPath("$.assentosDisponiveis").value(120));
        assertThat(assentos.findById(reserva)).isPresent();
        UUID failed=UUID.randomUUID();
        reserve(flightId, failed).andExpect(status().isOk());
        internal(delete("/internal/assentos/"+failed)).andExpect(status().isNoContent());
        assertThat(assentos.findById(failed)).isEmpty();
    }
    @Test void pastAndUnknownFlightsAreRejected() throws Exception {
        reserve("FL-001_2000-01-01", UUID.randomUUID()).andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Este voo já partiu"));
        reserve("FL-999_2030-01-01", UUID.randomUUID()).andExpect(status().isNotFound());
        assertThat(assentos.count()).isZero();
    }
    @Test void internalApiRequiresServiceToken() throws Exception {
        mvc.perform(post("/internal/voos/"+flightId+"/assentos").contentType("application/json")
            .content("{\"reservaId\":\""+UUID.randomUUID()+"\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/internal/assentos/"+UUID.randomUUID()+"/cancelar").header("X-Internal-Token", "wrong")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/voos")).andExpect(status().isUnauthorized());
        assertThat(assentos.count()).isZero();
    }
    @Test void concurrentReservationsCannotSellTheLastSeatTwice() throws Exception {
        flightId="FL-004_"+flightId.substring(7);
        for (int i=0; i<14; i++) reserve(flightId, UUID.randomUUID()).andExpect(status().isOk());
        mvc.perform(get("/api/voos/"+flightId)).andExpect(jsonPath("$.assentosDisponiveis").value(1));
        CountDownLatch start=new CountDownLatch(1);
        try (ExecutorService executor=Executors.newFixedThreadPool(2)) {
            List<Future<Integer>> results=new ArrayList<>();
            for (int i=0; i<2; i++) results.add(executor.submit(() -> {
                start.await();
                return reserve(flightId, UUID.randomUUID()).andReturn().getResponse().getStatus();
            }));
            start.countDown();
            assertThat(List.of(results.get(0).get(10, TimeUnit.SECONDS), results.get(1).get(10, TimeUnit.SECONDS)))
                .containsExactlyInAnyOrder(200, 409);
        }
        mvc.perform(get("/api/voos/"+flightId)).andExpect(jsonPath("$.assentosDisponiveis").value(0));
    }
    @Test void corsAllowsConfiguredFrontendOnly() throws Exception {
        mvc.perform(options("/api/voos").header("Origin", "http://localhost:3000").header("Access-Control-Request-Method", "GET"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mvc.perform(options("/api/voos").header("Origin", "https://untrusted.example")
            .header("Access-Control-Request-Method", "GET")).andExpect(status().isForbidden());
    }
}

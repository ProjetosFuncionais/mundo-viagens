package br.com.mundoviagens.reservas;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import java.time.Clock;
@SpringBootApplication
public class ReservasApplication {
    public static void main(String[] args) { SpringApplication.run(ReservasApplication.class, args); }
    @Bean Clock clock() { return Clock.systemUTC(); }
}

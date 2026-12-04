package br.com.mundoviagens.usuarios;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import java.time.Clock;
@SpringBootApplication
public class UsuariosApplication {
    public static void main(String[] args) { SpringApplication.run(UsuariosApplication.class, args); }
    @Bean Clock clock() { return Clock.systemUTC(); }
}

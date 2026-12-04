package br.com.mundoviagens.voos.repository;

import br.com.mundoviagens.voos.domain.AssentoReservado;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface AssentoRepository extends JpaRepository<AssentoReservado, UUID> {
    long countByFlightIdAndCanceladoFalse(String flightId);
}

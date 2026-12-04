package br.com.mundoviagens.reservas.repository;
import br.com.mundoviagens.reservas.domain.Reserva;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface ReservaRepository extends JpaRepository<Reserva, UUID> {
    List<Reserva> findByUserIdOrderByCreatedAtDesc(UUID userId);
    List<Reserva> findAllByOrderByCreatedAtDesc();
    @Query("select r.userId from Reserva r where r.id = :id")
    Optional<UUID> findOwnerIdById(UUID id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reserva r where r.id = :id")
    Optional<Reserva> findLockedById(UUID id);
}

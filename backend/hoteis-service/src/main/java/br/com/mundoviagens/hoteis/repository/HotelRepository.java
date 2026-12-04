package br.com.mundoviagens.hoteis.repository;
import br.com.mundoviagens.hoteis.domain.Hotel;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface HotelRepository extends JpaRepository<Hotel, UUID> {
    List<Hotel> findAllByOrderByNome();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Hotel h where h.id = :id")
    Optional<Hotel> findLockedById(UUID id);
}

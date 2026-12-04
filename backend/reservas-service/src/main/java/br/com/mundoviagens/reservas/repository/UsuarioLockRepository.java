package br.com.mundoviagens.reservas.repository;
import br.com.mundoviagens.reservas.domain.UsuarioLock;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface UsuarioLockRepository extends JpaRepository<UsuarioLock, UUID> {
    @Modifying
    @Query(nativeQuery=true, value="INSERT INTO {h-schema}usuario_locks (user_id) VALUES (:id) ON CONFLICT DO NOTHING")
    void insertIfAbsent(UUID id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from UsuarioLock l where l.userId = :id")
    Optional<UsuarioLock> findLockedById(UUID id);
}

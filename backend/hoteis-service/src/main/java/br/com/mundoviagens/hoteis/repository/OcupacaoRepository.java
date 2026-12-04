package br.com.mundoviagens.hoteis.repository;
import br.com.mundoviagens.hoteis.domain.Ocupacao;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.*;
public interface OcupacaoRepository extends JpaRepository<Ocupacao, UUID> {
    boolean existsByHotelId(UUID hotelId);
    @Query("select o.chegada from Ocupacao o where o.hotel.id = :hotelId and o.cancelada = false and o.chegada > :earliestArrival and o.chegada < :checkout")
    List<Instant> findOverlappingArrivals(UUID hotelId, Instant earliestArrival, Instant checkout);
}

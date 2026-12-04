package br.com.mundoviagens.voos.domain;

import jakarta.persistence.*;

/** Uma linha por rota permite serializar reservas concorrentes entre instâncias do serviço. */
@Entity
@Table(name="flight_routes")
public class FlightRoute {
    @Id @Column(length=6)
    private String id;
    public String getId() { return id; }
}

package br.com.mundoviagens.reservas.domain;

import jakarta.persistence.*;
import java.util.UUID;

/**
 * O usuário pertence a outro serviço, então não há linha local para bloquear.
 * Esta tabela serve apenas para serializar criação e cancelamento de reservas do mesmo usuário.
 */
@Entity
@Table(name = "usuario_locks")
public class UsuarioLock {
    @Id
    private UUID userId;
    public UUID getUserId() { return userId; }
}

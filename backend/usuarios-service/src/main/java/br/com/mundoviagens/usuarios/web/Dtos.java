package br.com.mundoviagens.usuarios.web;
import br.com.mundoviagens.usuarios.domain.*;
import jakarta.validation.constraints.*;
import java.util.UUID;
import java.time.Instant;

public final class Dtos {
    private Dtos() {}
    public record RegisterRequest(@NotBlank @Size(max=120) String nome,
        @NotBlank @Pattern(regexp="[0-9]{11}", message="deve conter 11 dígitos") String cpf,
        @NotBlank @Email @Size(max=254) String email,
        @NotBlank @Size(min=8, max=72) String password) {}
    public record LoginRequest(@NotBlank @Email String email, @NotBlank @Size(max=72) String password) {}
    public record UserResponse(UUID id, String nome, String cpf, String email, Role role, boolean bloqueado) {
        public static UserResponse from(User u) {
            return new UserResponse(u.getId(), u.getNome(), u.getCpf(), u.getEmail(), u.getRole(), u.getBloqueado());
        }
    }
    public record AuthResponse(String token, Instant expiresAt, UserResponse user) {}
    public record BloqueioRequest(@NotNull Boolean bloqueado) {}
}

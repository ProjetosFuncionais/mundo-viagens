package br.com.mundoviagens.usuarios.web;
import br.com.mundoviagens.usuarios.service.UserService;
import br.com.mundoviagens.usuarios.web.Dtos.*;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.UUID;

/** API consumida pelos serviços de hotéis e reservas (protegida por INTERNAL_TOKEN). */
@RestController
@RequestMapping("/internal/usuarios")
public class InternalUserController {
    private final UserService users;
    public InternalUserController(UserService users) { this.users=users; }
    @GetMapping("/{id}") public UserResponse get(@PathVariable UUID id) { return users.get(id); }
    @PutMapping("/{id}/bloqueio")
    public UserResponse block(@PathVariable UUID id, @Valid @RequestBody BloqueioRequest request) {
        return users.setBlocked(id, request.bloqueado());
    }
}

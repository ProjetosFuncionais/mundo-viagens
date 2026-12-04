package br.com.mundoviagens.usuarios.web;
import br.com.mundoviagens.usuarios.service.UserService;
import br.com.mundoviagens.usuarios.web.Dtos.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import java.util.*;

@RestController
@RequestMapping("/api/clientes")
@PreAuthorize("hasAnyRole('ATENDENTE', 'GERENTE', 'DONA')")
public class UserController {
    private final UserService users;
    public UserController(UserService users) { this.users=users; }
    @GetMapping public List<UserResponse> customers() { return users.customers(); }
    @PatchMapping("/{id}/bloqueio")
    public UserResponse block(@PathVariable UUID id, @Valid @RequestBody BloqueioRequest request) {
        return users.blockCustomer(id, request.bloqueado());
    }
}

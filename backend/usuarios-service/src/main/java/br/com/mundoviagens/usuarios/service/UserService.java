package br.com.mundoviagens.usuarios.service;
import br.com.mundoviagens.usuarios.domain.*;
import br.com.mundoviagens.usuarios.repository.UserRepository;
import br.com.mundoviagens.usuarios.web.Dtos.UserResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
import java.util.*;
@Service
public class UserService {
    private final UserRepository users;
    public UserService(UserRepository users) { this.users=users; }
    @Transactional(readOnly=true)
    public List<UserResponse> customers() { return users.findByRoleOrderByNome(Role.CLIENTE).stream().map(UserResponse::from).toList(); }
    @Transactional(readOnly=true)
    public UserResponse get(UUID id) { return UserResponse.from(users.findById(id).orElseThrow(() -> notFound("Usuário não encontrado"))); }
    /** Operação da agência: apenas clientes podem ser bloqueados ou desbloqueados manualmente. */
    @Transactional
    public UserResponse blockCustomer(UUID id, boolean blocked) {
        User user=users.findLockedById(id).orElseThrow(() -> notFound("Cliente não encontrado"));
        if (user.getRole() != Role.CLIENTE) throw new ResponseStatusException(BAD_REQUEST, "Somente clientes podem ser gerenciados por esta operação");
        user.setBloqueado(blocked); return UserResponse.from(user);
    }
    /** Chamada pelo serviço de reservas quando a regra de cancelamentos bloqueia o usuário. */
    @Transactional
    public UserResponse setBlocked(UUID id, boolean blocked) {
        User user=users.findLockedById(id).orElseThrow(() -> notFound("Usuário não encontrado"));
        user.setBloqueado(blocked); return UserResponse.from(user);
    }
    private static ResponseStatusException notFound(String message) { return new ResponseStatusException(NOT_FOUND, message); }
}

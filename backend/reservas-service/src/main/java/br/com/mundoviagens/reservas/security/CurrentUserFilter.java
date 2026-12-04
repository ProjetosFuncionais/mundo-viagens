package br.com.mundoviagens.reservas.security;

import br.com.mundoviagens.reservas.client.UsuariosClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;

/**
 * Depois de validar o JWT, consulta o usuarios-service para obter a role atual do usuário.
 * Assim uma alteração de role vale imediatamente, sem esperar o token expirar.
 */
public class CurrentUserFilter extends OncePerRequestFilter {
    private final UsuariosClient usuarios;
    private final ObjectMapper json;
    public CurrentUserFilter(UsuariosClient usuarios, ObjectMapper json) { this.usuarios=usuarios; this.json=json; }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        var strategy=SecurityContextHolder.getContextHolderStrategy();
        if (strategy.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
            UsuariosClient.Usuario user;
            try { user=usuarios.get(UUID.fromString(token.getName())); }
            catch (ResponseStatusException ex) {
                boolean deleted=ex.getStatusCode().value() == 404;
                response.setStatus(deleted ? 401 : ex.getStatusCode().value());
                response.setContentType("application/json;charset=UTF-8");
                json.writeValue(response.getWriter(), Map.of("message", deleted ? "Sessão inválida ou expirada. Entre novamente." : String.valueOf(ex.getReason())));
                return;
            }
            var context=strategy.createEmptyContext();
            context.setAuthentication(new JwtAuthenticationToken(token.getToken(), List.of(new SimpleGrantedAuthority("ROLE_" + user.role())), token.getName()));
            strategy.setContext(context);
        }
        chain.doFilter(request, response);
    }
}

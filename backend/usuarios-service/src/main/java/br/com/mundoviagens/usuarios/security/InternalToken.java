package br.com.mundoviagens.usuarios.security;
import org.springframework.security.authorization.*;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Rotas /internal/** só aceitam chamadas de outros microsserviços, que enviam o segredo compartilhado INTERNAL_TOKEN. */
public final class InternalToken {
    public static final String HEADER = "X-Internal-Token";
    private InternalToken() {}
    public static AuthorizationManager<RequestAuthorizationContext> required(String expected) {
        byte[] secret = expected.getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) throw new IllegalArgumentException("INTERNAL_TOKEN deve ter pelo menos 32 bytes");
        return (auth, context) -> {
            String sent = context.getRequest().getHeader(HEADER);
            return new AuthorizationDecision(sent != null && MessageDigest.isEqual(secret, sent.getBytes(StandardCharsets.UTF_8)));
        };
    }
}

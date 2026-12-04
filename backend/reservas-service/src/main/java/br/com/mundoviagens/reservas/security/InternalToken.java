package br.com.mundoviagens.reservas.security;

/** Cabeçalho com o segredo compartilhado INTERNAL_TOKEN, enviado nas chamadas às rotas /internal/** dos outros serviços. */
public final class InternalToken {
    public static final String HEADER = "X-Internal-Token";
    private InternalToken() {}
}

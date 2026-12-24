package com.plataforma.agendamento.web.publico;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/**
 * Identidade do cliente autenticado com Google (papel {@code CLIENTE}), extraída da sessão.
 *
 * @param subject identificador (subject) do Google
 * @param email e-mail verificado
 * @param nome nome informado pelo Google
 */
public record ClienteLogado(String subject, String email, String nome) {

    /**
     * Extrai o cliente da autenticação atual.
     *
     * @param authentication autenticação (pode ser nula ou anônima)
     * @return cliente logado, ou {@code null} se não houver login de cliente
     */
    public static ClienteLogado de(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof OidcUser oidc)
                || authentication.getAuthorities().stream().noneMatch(a -> "ROLE_CLIENTE".equals(a.getAuthority()))) {
            return null;
        }
        String nome = oidc.getFullName() != null ? oidc.getFullName() : oidc.getEmail();
        return new ClienteLogado(oidc.getSubject(), oidc.getEmail(), nome);
    }
}

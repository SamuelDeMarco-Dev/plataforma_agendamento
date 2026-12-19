package com.plataforma.agendamento.web.auth;

import com.plataforma.agendamento.application.auth.AuthService.TokenEmitido;

/**
 * Token JWT retornado no login/registro.
 *
 * @param token JWT (enviar como {@code Authorization: Bearer <token>})
 * @param tipo tipo do token ({@code Bearer})
 * @param expiraEmSegundos validade em segundos
 * @param papel papel do usuário
 */
public record TokenResponse(String token, String tipo, long expiraEmSegundos, String papel) {

    /**
     * Converte o token emitido.
     *
     * @param t token emitido
     * @return resposta
     */
    public static TokenResponse de(TokenEmitido t) {
        return new TokenResponse(t.token(), "Bearer", t.expiraEmSegundos(), t.papel().name());
    }
}

package com.plataforma.agendamento.web.admin;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

/**
 * Leitura e gravação do cookie HTTP que registra o último identificador de agendamento visto
 * pelo administrador no painel, permitindo listar "novos desde a última visita" sem alterar o schema.
 */
final class AdminCookieVisita {

    /** Nome do cookie persistente de última visita do painel. */
    static final String NOME_COOKIE = "admin_ultimo_agendamento_id";

    private static final Duration DURACAO = Duration.ofDays(180);

    private AdminCookieVisita() {
    }

    /**
     * Lê o último identificador de agendamento visto na requisição atual.
     *
     * @param request requisição HTTP
     * @return identificador armazenado, ou {@code 0} se ausente ou inválido
     */
    static long lerUltimoIdVisto(HttpServletRequest request) {
        if (request == null || request.getCookies() == null) {
            return 0L;
        }
        for (Cookie cookie : request.getCookies()) {
            if (NOME_COOKIE.equals(cookie.getName()) && cookie.getValue() != null) {
                try {
                    long valor = Long.parseLong(cookie.getValue().trim());
                    return Math.max(0L, valor);
                } catch (NumberFormatException ex) {
                    return 0L;
                }
            }
        }
        return 0L;
    }

    /**
     * Atualiza o cookie de última visita na resposta HTTP.
     *
     * @param request requisição HTTP (usada para detectar HTTPS)
     * @param response resposta HTTP
     * @param maxId maior identificador de agendamento já visto
     */
    static void registrarVisita(HttpServletRequest request, HttpServletResponse response, long maxId) {
        ResponseCookie cookie = ResponseCookie.from(NOME_COOKIE, String.valueOf(Math.max(0L, maxId)))
                .httpOnly(true)
                .secure(request != null && request.isSecure())
                .sameSite("Lax")
                .path("/admin")
                .maxAge(DURACAO)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}

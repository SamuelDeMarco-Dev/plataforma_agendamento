package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.infrastructure.security.SecurityConfig;
import jakarta.servlet.http.HttpSession;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Início do login do cliente com Google a partir de {@code /agendar}: marca a sessão como login de
 * cliente (nunca administrativo) e delega ao mesmo client OAuth do painel.
 */
@Controller
public class ClienteLoginController {

    private static final Set<String> RETORNOS = Set.of("/agendar", "/meus-agendamentos");

    private static final Pattern RETORNO_AUTOATENDIMENTO = Pattern.compile("^/agendamento/[A-Za-z0-9_-]{1,64}$");

    private final String googleClientId;

    /**
     * Cria o controller.
     *
     * @param googleClientId client id do Google ({@code nao-configurado} desativa o login)
     */
    public ClienteLoginController(
            @Value("${spring.security.oauth2.client.registration.google.client-id:}") String googleClientId) {
        this.googleClientId = googleClientId;
    }

    /**
     * Redireciona ao Google guardando o destino de retorno na sessão.
     *
     * @param retorno destino após o login ({@code /agendar}, {@code /meus-agendamentos}
     *     ou {@code /agendamento/{token}})
     * @param sessao sessão HTTP
     * @return redirecionamento para o fluxo OAuth2 (ou de volta a {@code /agendar} sem Google configurado)
     */
    @GetMapping("/cliente/entrar")
    public String entrar(@RequestParam(defaultValue = "/agendar") String retorno, HttpSession sessao) {
        if (googleClientId.isBlank() || "nao-configurado".equals(googleClientId)) {
            return "redirect:/agendar";
        }
        sessao.setAttribute(SecurityConfig.ATRIBUTO_RETORNO_CLIENTE,
                RETORNOS.contains(retorno) || RETORNO_AUTOATENDIMENTO.matcher(retorno).matches()
                        ? retorno : "/agendar");
        return "redirect:/oauth2/authorization/google";
    }
}

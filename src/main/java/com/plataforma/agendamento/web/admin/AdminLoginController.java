package com.plataforma.agendamento.web.admin;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * Telas de autenticação Google SSO e acesso negado do painel administrativo.
 */
@Controller
public class AdminLoginController {

    /**
     * Exibe a tela de login com Google; redireciona para {@code /admin} se o usuário já for admin.
     *
     * @param authentication autenticação atual, se houver
     * @return view de login ou redirecionamento para o painel
     */
    @GetMapping("/login")
    public String login(Authentication authentication) {
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getAuthorities().stream()
                        .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            return "redirect:/admin";
        }
        return "admin/login";
    }

    /**
     * Exibe a página de acesso restrito para usuários autenticados sem papel {@code ADMIN}.
     *
     * @param response resposta HTTP para garantir status 403
     * @return view de acesso negado
     */
    @RequestMapping(value = "/acesso-negado", method = {RequestMethod.GET, RequestMethod.POST})
    public String acessoNegado(HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        return "admin/acesso-negado";
    }
}

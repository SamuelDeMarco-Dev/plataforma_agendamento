package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.infrastructure.security.DevLoginConfig;
import com.plataforma.agendamento.infrastructure.security.SecurityConfig;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * Telas de autenticação Google SSO e acesso negado do painel administrativo.
 */
@Controller
public class AdminLoginController {

    private static final String NAO_CONFIGURADO = "nao-configurado";

    private final String googleClientId;
    private final boolean loginLocal;

    /**
     * Cria o controlador.
     *
     * @param googleClientId ID do cliente OAuth do Google
     * @param loginLocal provedor do login local (presente apenas no perfil {@code dev})
     */
    public AdminLoginController(@Value("${spring.security.oauth2.client.registration.google.client-id:}")
            String googleClientId, ObjectProvider<DevLoginConfig.DevAdminLogin> loginLocal) {
        this.googleClientId = googleClientId;
        this.loginLocal = loginLocal.getIfAvailable() != null;
    }

    /**
     * Exibe a tela de login com Google; redireciona para {@code /admin} se o usuário já for admin.
     *
     * @param authentication autenticação atual, se houver
     * @param model modelo da view
     * @param request requisição (descarta a marca de login de cliente de uma tentativa anterior)
     * @return view de login ou redirecionamento para o painel
     */
    @GetMapping("/login")
    public String login(Authentication authentication, Model model, HttpServletRequest request) {
        HttpSession sessao = request.getSession(false);
        if (sessao != null) {
            sessao.removeAttribute(SecurityConfig.ATRIBUTO_RETORNO_CLIENTE);
        }
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getAuthorities().stream()
                        .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            return "redirect:/admin";
        }
        model.addAttribute("googleConfigurado",
                !googleClientId.isBlank() && !NAO_CONFIGURADO.equals(googleClientId));
        model.addAttribute("loginLocal", loginLocal);
        return "admin/login";
    }

    /**
     * Exibe a página de acesso restrito para usuários autenticados sem papel {@code ADMIN}.
     *
     * @param response resposta HTTP para garantir status 403
     * @param authentication autenticação atual, se houver
     * @param model modelo da view
     * @return view de acesso negado
     */
    @RequestMapping(value = "/acesso-negado", method = {RequestMethod.GET, RequestMethod.POST})
    public String acessoNegado(HttpServletResponse response, Authentication authentication, Model model) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        String email = AdminConfiguracoesController.emailDe(authentication);
        model.addAttribute("emailUsado", email.isEmpty() ? null : email);
        return "admin/acesso-negado";
    }
}

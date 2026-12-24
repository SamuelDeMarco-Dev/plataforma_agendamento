package com.plataforma.agendamento.e2e;

import com.plataforma.agendamento.application.auth.AuthService;
import com.plataforma.agendamento.application.cliente.ClienteContaService;
import com.plataforma.agendamento.infrastructure.security.SecurityConfig;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Configuração exclusiva de testes E2E que registra um endpoint de login Google SSO mockado.
 *
 * <p>O endpoint passa pelo mesmo {@code SecurityConfig.mapearPorOrigem} usado no
 * fluxo OIDC real (validação de e-mail verificado, sincronização em {@code usuario} e atribuição
 * de {@code ROLE_ADMIN} ou {@code ROLE_CLIENTE}), salvando a sessão real do Spring Security sem
 * alterar a configuração de segurança de produção.</p>
 */
@TestConfiguration(proxyBeanMethods = false)
class MockGoogleSsoTestConfig {

    static final String ROTA_MOCK_LOGIN = "/test/mock-google-login";

    /**
     * Controller de apoio apenas no contexto de testes E2E para simular o retorno OIDC do Google.
     */
    @Controller
    static class MockGoogleLoginController {

        private final AuthService authService;
        private final ClienteContaService contaService;
        private final SecurityContextRepository securityContextRepository =
                new HttpSessionSecurityContextRepository();

        MockGoogleLoginController(AuthService authService, ClienteContaService contaService) {
            this.authService = authService;
            this.contaService = contaService;
        }

        @GetMapping(ROTA_MOCK_LOGIN)
        String autenticar(
                @RequestParam String email,
                @RequestParam(defaultValue = "Usuário E2E") String nome,
                @RequestParam(defaultValue = "true") boolean verificado,
                @RequestParam(defaultValue = "/admin") String destino,
                HttpServletRequest request,
                HttpServletResponse response) {
            Instant agora = Instant.now();
            Map<String, Object> claims = Map.of(
                    "sub", "mock-" + email,
                    "email", email,
                    "email_verified", verificado,
                    "name", nome);
            OidcIdToken idToken = new OidcIdToken("mock-id-token", agora, agora.plusSeconds(3600), claims);
            OidcUserInfo userInfo = new OidcUserInfo(claims);
            OidcUser oidcBruto = new DefaultOidcUser(
                    List.of(new OidcUserAuthority(idToken, userInfo)), idToken, userInfo);

            OidcUser oidcMapeado;
            try {
                oidcMapeado = SecurityConfig.mapearPorOrigem(oidcBruto, authService, contaService);
            } catch (OAuth2AuthenticationException ex) {
                return "redirect:/login?error";
            }

            OAuth2AuthenticationToken auth = new OAuth2AuthenticationToken(
                    oidcMapeado, oidcMapeado.getAuthorities(), "google");
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, request, response);

            Object retornoCliente = request.getSession().getAttribute(SecurityConfig.ATRIBUTO_RETORNO_CLIENTE);
            request.getSession().removeAttribute(SecurityConfig.ATRIBUTO_RETORNO_CLIENTE);
            if (retornoCliente instanceof String retorno) {
                destino = retorno;
            }
            String redirecionamento = (destino != null && destino.startsWith("/") && !destino.startsWith("//"))
                    ? destino
                    : "/admin";
            return "redirect:" + redirecionamento;
        }
    }
}

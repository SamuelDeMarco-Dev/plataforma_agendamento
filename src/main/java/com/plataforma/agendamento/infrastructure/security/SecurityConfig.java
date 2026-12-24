package com.plataforma.agendamento.infrastructure.security;

import com.plataforma.agendamento.application.auth.AuthService;
import com.plataforma.agendamento.application.cliente.ClienteContaService;
import com.plataforma.agendamento.domain.usuario.Papel;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Segurança com login Google (OAuth2/OIDC) e sessão: {@code /api/**} e {@code /admin/**} exigem
 * papel {@code ADMIN}; {@code /api/publico/**}, {@code /agendar/**}, {@code /agendamento/**},
 * {@code /login}, recursos estáticos, Swagger e health são abertos.
 *
 * <p>Falhas de autenticação (401) e de autorização (403) em {@code /api/**} são delegadas ao
 * {@code ApiExceptionHandler}, mantendo o formato padronizado de erro. Em {@code /admin/**},
 * acessos sem login redirecionam para {@code /login} e usuários sem papel {@code ADMIN} recebem
 * a tela {@code /acesso-negado} (403). CSRF fica desligado apenas para {@code /api/**}, que é
 * consumida por clientes não-navegador e pelo Swagger na mesma origem. Cabeçalhos de segurança
 * (CSP, HSTS, anti-sniff, referrer e frame-options) são aplicados nas respostas.</p>
 */
@Configuration
public class SecurityConfig {

    private static final String API = "/api/**";
    private static final String ADMIN = "/admin/**";

    /** Atributo de sessão que marca o login como de cliente e guarda o destino de retorno. */
    public static final String ATRIBUTO_RETORNO_CLIENTE = "login.cliente.retorno";

    /** Política de segurança de conteúdo compatível com o Swagger UI e o fluxo OIDC. */
    static final String CONTENT_SECURITY_POLICY =
            "default-src 'self'; base-uri 'self'; frame-ancestors 'none'; "
                    + "img-src 'self' data: https:; script-src 'self' 'unsafe-inline'; "
                    + "style-src 'self' 'unsafe-inline'; form-action 'self' https://accounts.google.com";

    /**
     * Cadeia de filtros de segurança.
     *
     * @param http configurador
     * @param resolver resolvedor de exceções do MVC (encaminha ao {@code ApiExceptionHandler})
     * @param oidcService serviço que atribui o papel ao usuário do Google
     * @param devUsers usuários locais (existe apenas no perfil {@code dev})
     * @param devLogin credenciais do login local (existe apenas no perfil {@code dev})
     * @return cadeia configurada
     * @throws Exception em erro de configuração
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver,
            OAuth2UserService<OidcUserRequest, OidcUser> oidcService,
            ObjectProvider<UserDetailsService> devUsers,
            ObjectProvider<DevLoginConfig.DevAdminLogin> devLogin) throws Exception {
        PathPatternRequestMatcher apiMatcher = PathPatternRequestMatcher.withDefaults().matcher(API);
        LoginUrlAuthenticationEntryPoint loginEntryPoint = new LoginUrlAuthenticationEntryPoint("/login");
        PathPatternRequestMatcher clienteMatcher =
                PathPatternRequestMatcher.withDefaults().matcher("/meus-agendamentos/**");
        http.csrf(csrf -> csrf.ignoringRequestMatchers(API))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/meus-agendamentos", "/meus-agendamentos/**").hasRole("CLIENTE")
                        .requestMatchers("/api/publico/**", "/agendar/**", "/agendamento/**", "/cliente/entrar",
                                "/actuator/health", "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs/**", "/login", "/acesso-negado",
                                "/css/**", "/js/**", "/images/**", "/favicon.ico")
                        .permitAll()
                        .requestMatchers(API).hasRole("ADMIN")
                        .requestMatchers("/admin", ADMIN).hasRole("ADMIN")
                        .anyRequest().permitAll())
                .oauth2Login(oauth -> oauth
                        .loginPage("/login")
                        .successHandler(sucessoLogin())
                        .userInfoEndpoint(u -> u.oidcUserService(oidcService)))
                .logout(logout -> logout.logoutSuccessHandler((req, res, auth) -> res.sendRedirect(
                        "painel".equals(req.getParameter("origem")) || auth != null && auth.getAuthorities().stream()
                                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))
                                ? "/login?logout" : "/agendar")))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        .frameOptions(frame -> frame.deny())
                        .contentTypeOptions(contentType -> {})
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31536000)))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> {
                            if (apiMatcher.matches(req)) {
                                resolver.resolveException(req, res, null, e);
                            } else if (clienteMatcher.matches(req)) {
                                res.sendRedirect(req.getContextPath() + "/cliente/entrar?retorno=/meus-agendamentos");
                            } else {
                                loginEntryPoint.commence(req, res, e);
                            }
                        })
                        .accessDeniedHandler((req, res, e) -> {
                            if (apiMatcher.matches(req)) {
                                resolver.resolveException(req, res, null, e);
                            } else {
                                res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                                req.getRequestDispatcher("/acesso-negado").forward(req, res);
                            }
                        }));
        if (devLogin.getIfAvailable() != null) {
            http.userDetailsService(devUsers.getObject())
                    .formLogin(form -> form.loginPage("/login").loginProcessingUrl("/login")
                            .defaultSuccessUrl("/admin", true).failureUrl("/login?error"));
        }
        return http.build();
    }

    /**
     * Destino após o login Google: cliente iniciado em {@code /agendar} volta para a página de
     * origem (sem acesso ao painel); o login do painel segue para {@code /admin}.
     *
     * @return handler de sucesso
     */
    @Bean
    public AuthenticationSuccessHandler sucessoLogin() {
        return (req, res, auth) -> {
            String retorno = consumirRetornoCliente(req.getSession(false));
            res.sendRedirect(req.getContextPath() + (retorno != null ? retorno : "/admin"));
        };
    }

    /**
     * Serviço OIDC que registra o usuário e concede {@code ROLE_ADMIN} ou {@code ROLE_CLIENTE}.
     *
     * @param authService sincronização de usuários (injetado pelo contêiner)
     * @param contaService vínculo de clientes com a conta Google
     * @return serviço de usuário OIDC
     */
    @Bean
    public OAuth2UserService<OidcUserRequest, OidcUser> oidcUserService(AuthService authService,
            ClienteContaService contaService) {
        OidcUserService delegate = new OidcUserService();
        return request -> mapearPorOrigem(delegate.loadUser(request), authService, contaService);
    }

    /**
     * Escolhe o mapeamento pela origem do login guardada na sessão: iniciado por
     * {@code /cliente/entrar} é login de cliente (nunca administrativo, sem bootstrap do dono);
     * caso contrário é o login do painel.
     *
     * @param oidc usuário retornado pelo Google
     * @param authService sincronização de usuários do painel
     * @param contaService vínculo de clientes
     * @return usuário com autoridade de papel
     */
    public static OidcUser mapearPorOrigem(OidcUser oidc, AuthService authService,
            ClienteContaService contaService) {
        return origemCliente() ? mapearCliente(oidc, contaService) : mapear(oidc, authService);
    }

    /**
     * Mapeia um login de cliente: apenas {@code ROLE_CLIENTE}, sem tocar na tabela de usuários
     * (não cria administradores nem dispara o bootstrap do dono) e vinculando o cadastro de cliente
     * pelo subject ou e-mail.
     *
     * @param oidc usuário retornado pelo Google
     * @param contaService vínculo de clientes
     * @return usuário com {@code ROLE_CLIENTE}
     */
    public static OidcUser mapearCliente(OidcUser oidc, ClienteContaService contaService) {
        if (!Boolean.TRUE.equals(oidc.getEmailVerified())) {
            throw new OAuth2AuthenticationException("email_nao_verificado");
        }
        contaService.buscarConta(oidc.getSubject(), oidc.getEmail());
        List<GrantedAuthority> authorities = new ArrayList<>(oidc.getAuthorities());
        authorities.add(new SimpleGrantedAuthority("ROLE_" + Papel.CLIENTE.name()));
        return new DefaultOidcUser(authorities, oidc.getIdToken(), oidc.getUserInfo());
    }

    private static boolean origemCliente() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        return attrs != null && attrs.getAttribute(ATRIBUTO_RETORNO_CLIENTE, RequestAttributes.SCOPE_SESSION) != null;
    }

    /**
     * Lê e remove o destino de retorno do login de cliente guardado na sessão.
     *
     * @param sessao sessão atual (pode ser nula)
     * @return destino relativo, ou {@code null} se o login não foi iniciado por um cliente
     */
    static String consumirRetornoCliente(HttpSession sessao) {
        if (sessao == null) {
            return null;
        }
        Object retorno = sessao.getAttribute(ATRIBUTO_RETORNO_CLIENTE);
        sessao.removeAttribute(ATRIBUTO_RETORNO_CLIENTE);
        return retorno instanceof String texto ? texto : null;
    }

    /**
     * Mapeia o usuário OIDC do Google para um usuário com o papel da aplicação.
     *
     * @param oidc usuário retornado pelo Google
     * @param authService sincronização de usuários
     * @return usuário com autoridade de papel
     */
    public static OidcUser mapear(OidcUser oidc, AuthService authService) {
        if (!Boolean.TRUE.equals(oidc.getEmailVerified())) {
            throw new OAuth2AuthenticationException("email_nao_verificado");
        }
        Papel papel = authService.sincronizar(oidc.getEmail(), oidc.getFullName()).getPapel();
        List<GrantedAuthority> authorities = new ArrayList<>(oidc.getAuthorities());
        authorities.add(new SimpleGrantedAuthority("ROLE_" + papel.name()));
        return new DefaultOidcUser(authorities, oidc.getIdToken(), oidc.getUserInfo());
    }
}

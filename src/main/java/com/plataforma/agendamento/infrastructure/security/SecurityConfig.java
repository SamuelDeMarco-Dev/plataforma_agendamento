package com.plataforma.agendamento.infrastructure.security;

import com.plataforma.agendamento.application.auth.AuthService;
import com.plataforma.agendamento.domain.usuario.Papel;
import jakarta.servlet.http.HttpServletResponse;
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
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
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
        http.csrf(csrf -> csrf.ignoringRequestMatchers(API))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/publico/**", "/agendar/**", "/agendamento/**",
                                "/actuator/health", "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs/**", "/login", "/acesso-negado",
                                "/css/**", "/js/**", "/images/**", "/favicon.ico")
                        .permitAll()
                        .requestMatchers(API).hasRole("ADMIN")
                        .requestMatchers("/admin", ADMIN).hasRole("ADMIN")
                        .anyRequest().permitAll())
                .oauth2Login(oauth -> oauth
                        .loginPage("/login")
                        .defaultSuccessUrl("/admin", true)
                        .userInfoEndpoint(u -> u.oidcUserService(oidcService)))
                .logout(logout -> logout.logoutSuccessUrl("/login?logout"))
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
     * Serviço OIDC que registra o usuário e concede {@code ROLE_ADMIN} ou {@code ROLE_CLIENTE}.
     *
     * @param authService sincronização de usuários (injetado pelo contêiner)
     * @return serviço de usuário OIDC
     */
    @Bean
    public OAuth2UserService<OidcUserRequest, OidcUser> oidcUserService(AuthService authService) {
        OidcUserService delegate = new OidcUserService();
        return request -> {
            OidcUser oidc = delegate.loadUser(request);
            return mapear(oidc, authService);
        };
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

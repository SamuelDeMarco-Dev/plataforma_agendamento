package com.plataforma.agendamento.infrastructure.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/**
 * Login local de administrador, existente <strong>somente</strong> no perfil {@code dev}.
 *
 * <p>Usuário e senha vêm de {@code DEV_ADMIN_USER} / {@code DEV_ADMIN_PASSWORD} (padrão
 * {@code admin} / {@code admin}). Fora do perfil {@code dev} (ex.: {@code prod}) o bean
 * {@link DevAdminLogin} não é criado e o formulário de login local não é habilitado.</p>
 */
@Configuration
@Profile("dev")
public class DevLoginConfig {

    /**
     * Marca de que o login local está ativo.
     *
     * @param usuario nome do usuário local
     * @param senha senha do usuário local
     */
    public record DevAdminLogin(String usuario, String senha) {
    }

    /**
     * Credenciais do administrador local de desenvolvimento.
     *
     * @param usuario valor de {@code DEV_ADMIN_USER}
     * @param senha valor de {@code DEV_ADMIN_PASSWORD}
     * @return credenciais
     */
    @Bean
    public DevAdminLogin devAdminLogin(@Value("${app.dev-admin.user:admin}") String usuario,
            @Value("${app.dev-admin.password:admin}") String senha) {
        return new DevAdminLogin(usuario, senha);
    }

    /**
     * Repositório em memória com o administrador local.
     *
     * @param login credenciais locais
     * @return serviço de detalhes de usuário
     */
    @Bean
    public UserDetailsService devUserDetailsService(DevAdminLogin login) {
        return new InMemoryUserDetailsManager(User.withUsername(login.usuario())
                .password("{noop}" + login.senha()).roles("ADMIN").build());
    }
}

package com.plataforma.agendamento.application.auth;

import com.plataforma.agendamento.domain.usuario.Papel;
import com.plataforma.agendamento.infrastructure.usuario.UsuarioRepository;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Cria o administrador inicial a partir de {@code app.admin.email}/{@code app.admin.senha}
 * (variáveis {@code ADMIN_EMAIL}/{@code ADMIN_SENHA}), se definidos e ainda não cadastrados.
 */
@Component
public class AdminInicial implements ApplicationRunner {

    private final AuthService authService;
    private final UsuarioRepository repository;
    private final String email;
    private final String senha;

    /**
     * Cria o inicializador.
     *
     * @param authService serviço de autenticação
     * @param repository repositório de usuários
     * @param email e-mail do administrador (vazio desativa)
     * @param senha senha do administrador (vazio desativa)
     */
    public AdminInicial(AuthService authService, UsuarioRepository repository,
            @Value("${app.admin.email:}") String email, @Value("${app.admin.senha:}") String senha) {
        this.authService = authService;
        this.repository = repository;
        this.email = email;
        this.senha = senha;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || senha.isBlank()
                || repository.existsByEmail(email.trim().toLowerCase(Locale.ROOT))) {
            return;
        }
        authService.registrar(email, senha, Papel.ADMIN);
    }
}

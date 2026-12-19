package com.plataforma.agendamento.application.auth;

import com.plataforma.agendamento.domain.usuario.Papel;
import com.plataforma.agendamento.domain.usuario.Usuario;
import com.plataforma.agendamento.infrastructure.usuario.UsuarioRepository;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sincroniza o usuário autenticado pelo Google e define seu papel: apenas e-mails listados em
 * {@code app.admin.emails} ({@code ADMIN_EMAILS}) viram {@link Papel#ADMIN}.
 */
@Service
public class AuthService {

    private final UsuarioRepository repository;
    private final Set<String> admins;

    /**
     * Cria o serviço.
     *
     * @param repository repositório de usuários
     * @param adminEmails e-mails de administradores separados por vírgula (vazio = nenhum)
     */
    public AuthService(UsuarioRepository repository, @Value("${app.admin.emails:}") String adminEmails) {
        this.repository = repository;
        this.admins = Arrays.stream(adminEmails.split(","))
                .map(AuthService::normalizar)
                .filter(e -> !e.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Cria ou atualiza o usuário a partir dos dados do Google.
     *
     * @param email e-mail verificado (normalizado em minúsculas)
     * @param nome nome de exibição (pode ser nulo)
     * @return usuário salvo, com o papel atual
     */
    @Transactional
    public Usuario sincronizar(String email, String nome) {
        String normalizado = normalizar(email);
        Papel papel = admins.contains(normalizado) ? Papel.ADMIN : Papel.CLIENTE;
        Usuario usuario = repository.findByEmail(normalizado).orElseGet(() -> new Usuario(normalizado, nome, papel));
        usuario.atualizar(nome, papel);
        return repository.save(usuario);
    }

    private static String normalizar(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}

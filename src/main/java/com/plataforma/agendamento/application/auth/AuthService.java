package com.plataforma.agendamento.application.auth;

import com.plataforma.agendamento.domain.usuario.Papel;
import com.plataforma.agendamento.domain.usuario.Usuario;
import com.plataforma.agendamento.infrastructure.usuario.UsuarioRepository;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sincroniza o usuário autenticado pelo Google e define seu papel: e-mails em
 * {@code app.admin.emails} ({@code ADMIN_EMAILS}), administradores já cadastrados e o primeiro
 * login (dono, quando não há administrador) viram {@link Papel#ADMIN}.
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
     * <p>Vira {@link Papel#ADMIN} quem está em {@code ADMIN_EMAILS}, quem já é administrador no
     * banco e, se ainda não existir nenhum administrador, o primeiro login (que passa a ser o
     * dono do estabelecimento).</p>
     *
     * @param email e-mail verificado (normalizado em minúsculas)
     * @param nome nome de exibição (pode ser nulo)
     * @return usuário salvo, com o papel atual
     */
    @Transactional
    public Usuario sincronizar(String email, String nome) {
        String normalizado = normalizar(email);
        Usuario usuario = repository.findByEmail(normalizado).orElse(null);
        boolean jaAdmin = usuario != null && usuario.getPapel() == Papel.ADMIN;
        boolean bootstrap = !normalizado.isEmpty() && !jaAdmin && !admins.contains(normalizado)
                && repository.countByPapel(Papel.ADMIN) == 0;
        Papel papel = jaAdmin || bootstrap || admins.contains(normalizado) ? Papel.ADMIN : Papel.CLIENTE;
        if (usuario == null) {
            usuario = new Usuario(normalizado, nome, papel);
        }
        usuario.atualizar(nome, papel);
        if (bootstrap) {
            usuario.setDono(true);
        }
        return repository.save(usuario);
    }

    /**
     * Lista os administradores cadastrados.
     *
     * @return administradores ordenados por e-mail
     */
    @Transactional(readOnly = true)
    public List<Usuario> listarAdmins() {
        return repository.findByPapelOrderByEmailAsc(Papel.ADMIN);
    }

    /**
     * Indica se o e-mail é administrador por configuração ({@code ADMIN_EMAILS}).
     *
     * @param email e-mail do usuário
     * @return {@code true} se constar na configuração
     */
    public boolean fixoPorConfiguracao(String email) {
        return admins.contains(normalizar(email));
    }

    /**
     * Concede o papel de administrador a um e-mail (cria o usuário se ainda não existir).
     *
     * @param email e-mail do novo administrador
     * @return usuário administrador
     * @throws AdminInvalidoException se o e-mail for inválido
     */
    @Transactional
    public Usuario adicionarAdmin(String email) {
        String normalizado = normalizar(email);
        if (!normalizado.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || normalizado.length() > 160) {
            throw new AdminInvalidoException("Informe um e-mail válido.");
        }
        Usuario usuario = repository.findByEmail(normalizado)
                .orElseGet(() -> new Usuario(normalizado, null, Papel.ADMIN));
        usuario.setPapel(Papel.ADMIN);
        return repository.save(usuario);
    }

    /**
     * Remove o papel de administrador de um usuário.
     *
     * @param id identificador do usuário
     * @param emailSolicitante e-mail de quem está removendo
     * @throws AdminInvalidoException se for o próprio usuário, o dono ou um e-mail fixo em configuração
     */
    @Transactional
    public void removerAdmin(Long id, String emailSolicitante) {
        Usuario alvo = repository.findById(id)
                .filter(u -> u.getPapel() == Papel.ADMIN)
                .orElseThrow(() -> new AdminInvalidoException("Administrador não encontrado."));
        if (alvo.isDono()) {
            throw new AdminInvalidoException("O dono do estabelecimento não pode ser removido.");
        }
        if (alvo.getEmail().equals(normalizar(emailSolicitante))) {
            throw new AdminInvalidoException("Você não pode remover o próprio acesso.");
        }
        if (admins.contains(alvo.getEmail())) {
            throw new AdminInvalidoException(
                    "Este e-mail é administrador fixo (ADMIN_EMAILS) e não pode ser removido aqui.");
        }
        alvo.setPapel(Papel.CLIENTE);
        repository.save(alvo);
    }

    private static String normalizar(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}

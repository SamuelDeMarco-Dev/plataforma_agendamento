package com.plataforma.agendamento.infrastructure.usuario;

import com.plataforma.agendamento.domain.usuario.Papel;
import com.plataforma.agendamento.domain.usuario.Usuario;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório de usuários.
 */
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /**
     * Busca pelo e-mail.
     *
     * @param email e-mail normalizado
     * @return usuário, se existir
     */
    Optional<Usuario> findByEmail(String email);

    /**
     * Indica se o e-mail já está em uso.
     *
     * @param email e-mail normalizado
     * @return {@code true} se existir
     */
    boolean existsByEmail(String email);

    /**
     * Conta usuários com o papel informado.
     *
     * @param papel papel de acesso
     * @return quantidade
     */
    long countByPapel(Papel papel);

    /**
     * Lista usuários com o papel informado, ordenados por e-mail.
     *
     * @param papel papel de acesso
     * @return usuários
     */
    List<Usuario> findByPapelOrderByEmailAsc(Papel papel);
}

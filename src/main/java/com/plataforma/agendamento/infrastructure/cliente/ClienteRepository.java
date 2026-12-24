package com.plataforma.agendamento.infrastructure.cliente;

import com.plataforma.agendamento.domain.cliente.Cliente;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório JPA de {@link Cliente}.
 */
public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    /**
     * Indica se existe cliente com o e-mail informado.
     *
     * @param email e-mail
     * @return {@code true} se existir
     */
    boolean existsByEmailIgnoreCase(String email);

    /**
     * Indica se existe outro cliente (id diferente) com o e-mail informado.
     *
     * @param email e-mail
     * @param id id a desconsiderar
     * @return {@code true} se existir
     */
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    /**
     * Busca o primeiro cliente cadastrado com o telefone/WhatsApp informado.
     *
     * @param telefone telefone/WhatsApp exato
     * @return cliente encontrado, se houver
     */
    Optional<Cliente> findFirstByTelefoneOrderByIdAsc(String telefone);

    /**
     * Busca o primeiro cadastro de cliente sem conta Google com o telefone informado (agendamento sem login).
     *
     * @param telefone telefone/WhatsApp exato
     * @return cliente encontrado, se houver
     */
    Optional<Cliente> findFirstByTelefoneAndGoogleSubjectIsNullOrderByIdAsc(String telefone);

    /**
     * Busca o cliente vinculado à conta Google.
     *
     * @param googleSubject subject do Google
     * @return cliente encontrado, se houver
     */
    Optional<Cliente> findByGoogleSubject(String googleSubject);

    /**
     * Busca cliente pelo e-mail, ignorando maiúsculas.
     *
     * @param email e-mail
     * @return cliente encontrado, se houver
     */
    Optional<Cliente> findByEmailIgnoreCase(String email);
}

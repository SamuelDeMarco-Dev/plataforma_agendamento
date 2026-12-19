package com.plataforma.agendamento.infrastructure;

import com.plataforma.agendamento.domain.Profissional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório JPA de {@link Profissional}.
 */
public interface ProfissionalRepository extends JpaRepository<Profissional, Long> {

    /**
     * Verifica se existe profissional com o e-mail informado.
     *
     * @param email e-mail
     * @return {@code true} se existir
     */
    boolean existsByEmailIgnoreCase(String email);

    /**
     * Verifica se outro profissional (id diferente) usa o e-mail informado.
     *
     * @param email e-mail
     * @param id identificador a ignorar
     * @return {@code true} se existir
     */
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
}

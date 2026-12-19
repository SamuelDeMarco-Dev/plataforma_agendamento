package com.plataforma.agendamento.infrastructure;

import com.plataforma.agendamento.domain.Servico;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório JPA de {@link Servico}.
 */
public interface ServicoRepository extends JpaRepository<Servico, Long> {
}

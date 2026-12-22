package com.plataforma.agendamento.infrastructure.estabelecimento;

import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório do estabelecimento.
 */
public interface EstabelecimentoRepository extends JpaRepository<Estabelecimento, Long> {
}

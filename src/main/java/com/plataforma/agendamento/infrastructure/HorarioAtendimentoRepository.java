package com.plataforma.agendamento.infrastructure;

import com.plataforma.agendamento.domain.HorarioAtendimento;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório JPA de {@link HorarioAtendimento}.
 */
public interface HorarioAtendimentoRepository extends JpaRepository<HorarioAtendimento, Long> {

    /**
     * Lista os horários de um profissional ordenados por dia e início.
     *
     * @param profissionalId identificador do profissional
     * @return horários
     */
    List<HorarioAtendimento> findByProfissionalIdOrderByDiaSemanaAscInicioAsc(Long profissionalId);

    /**
     * Busca um horário de um profissional.
     *
     * @param id identificador do horário
     * @param profissionalId identificador do profissional
     * @return horário, se existir
     */
    Optional<HorarioAtendimento> findByIdAndProfissionalId(Long id, Long profissionalId);
}

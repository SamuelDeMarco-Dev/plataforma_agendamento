package com.plataforma.agendamento.infrastructure.agendamento;

import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repositório JPA de {@link Agendamento}.
 */
public interface AgendamentoRepository
        extends JpaRepository<Agendamento, Long>, JpaSpecificationExecutor<Agendamento> {

    /**
     * Busca um agendamento pelo seu token público de autoatendimento.
     *
     * @param tokenPublico token público
     * @return agendamento, se encontrado
     */
    Optional<Agendamento> findByTokenPublico(String tokenPublico);

    /**
     * Agendamentos de um cliente, do mais recente para o mais antigo.
     *
     * @param clienteId id do cliente
     * @return agendamentos do cliente
     */
    List<Agendamento> findByClienteIdOrderByInicioDesc(Long clienteId);

    /**
     * Agendamentos com o status informado que começam no intervalo.
     *
     * @param status status
     * @param de início do intervalo (inclusive)
     * @param ate fim do intervalo (inclusive)
     * @return agendamentos encontrados
     */
    List<Agendamento> findByStatusAndInicioBetween(StatusAgendamento status, LocalDateTime de, LocalDateTime ate);

    /**
     * Indica se o profissional tem agendamento com o status informado sobreposto ao intervalo.
     *
     * @param profissionalId profissional
     * @param status status considerado ativo
     * @param inicio início do intervalo
     * @param fim fim do intervalo
     * @return {@code true} se houver sobreposição
     */
    @Query("select count(a) > 0 from Agendamento a where a.profissional.id = :profissionalId"
            + " and a.status = :status and a.inicio < :fim and a.fim > :inicio")
    boolean existeSobreposicao(@Param("profissionalId") Long profissionalId,
            @Param("status") StatusAgendamento status, @Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim);

    /**
     * Como {@link #existeSobreposicao}, mas ignorando o próprio agendamento (usado na remarcação).
     *
     * @param profissionalId profissional
     * @param status status considerado ativo
     * @param inicio início do intervalo
     * @param fim fim do intervalo
     * @param ignorarId agendamento a desconsiderar
     * @return {@code true} se houver sobreposição
     */
    @Query("select count(a) > 0 from Agendamento a where a.profissional.id = :profissionalId"
            + " and a.status = :status and a.inicio < :fim and a.fim > :inicio and a.id <> :ignorarId")
    boolean existeSobreposicaoExceto(@Param("profissionalId") Long profissionalId,
            @Param("status") StatusAgendamento status, @Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim, @Param("ignorarId") Long ignorarId);

    /**
     * Lista os agendamentos de um profissional com dado status que se sobrepõem ao período.
     *
     * @param profissionalId profissional
     * @param status status desejado
     * @param inicio início do período
     * @param fim fim do período
     * @return agendamentos sobrepostos
     */
    @Query("select a from Agendamento a where a.profissional.id = :profissionalId"
            + " and a.status = :status and a.inicio < :fim and a.fim > :inicio")
    List<Agendamento> findAtivosNoPeriodo(@Param("profissionalId") Long profissionalId,
            @Param("status") StatusAgendamento status, @Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim);

    /**
     * Conta agendamentos criados após o identificador informado.
     *
     * @param id último identificador já visto
     * @return quantidade de novos agendamentos
     */
    long countByIdGreaterThan(Long id);

    /**
     * Lista os 20 agendamentos mais recentes criados após o identificador informado.
     *
     * @param id último identificador já visto
     * @return lista ordenada do mais recente para o mais antigo
     */
    List<Agendamento> findTop20ByIdGreaterThanOrderByIdDesc(Long id);

    /**
     * Retorna o maior identificador de agendamento registrado, ou {@code 0} quando a tabela está vazia.
     *
     * @return maior id ou {@code 0}
     */
    @Query("select coalesce(max(a.id), 0) from Agendamento a")
    long findMaxId();

    /**
     * Lista agendamentos que começam dentro do período informado (com filtro opcional de profissional),
     * ordenados por início e id.
     *
     * @param inicio início inclusivo do período
     * @param fim fim exclusivo do período
     * @param profissionalId filtro opcional de profissional
     * @return agendamentos no período
     */
    @Query("select a from Agendamento a where a.inicio >= :inicio and a.inicio < :fim"
            + " and (:profissionalId is null or a.profissional.id = :profissionalId)"
            + " order by a.inicio asc, a.id asc")
    List<Agendamento> findNoPeriodo(@Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim,
            @Param("profissionalId") Long profissionalId);
}

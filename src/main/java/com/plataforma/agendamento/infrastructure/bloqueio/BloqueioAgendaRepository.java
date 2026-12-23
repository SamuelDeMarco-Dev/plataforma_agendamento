package com.plataforma.agendamento.infrastructure.bloqueio;

import com.plataforma.agendamento.domain.bloqueio.BloqueioAgenda;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repositório JPA de {@link BloqueioAgenda}.
 */
public interface BloqueioAgendaRepository extends JpaRepository<BloqueioAgenda, Long> {

    /**
     * Indica se existe algum bloqueio (geral ou do profissional) sobreposto ao intervalo informado.
     *
     * @param profissionalId identificador do profissional
     * @param inicio início do intervalo
     * @param fim fim do intervalo
     * @return {@code true} se houver bloqueio sobreposto
     */
    @Query("select count(b) > 0 from BloqueioAgenda b left join b.profissional p"
            + " where (p is null or p.id = :profissionalId)"
            + " and b.inicio < :fim and b.fim > :inicio")
    boolean existeBloqueio(@Param("profissionalId") Long profissionalId,
            @Param("inicio") LocalDateTime inicio, @Param("fim") LocalDateTime fim);

    /**
     * Lista os bloqueios gerais ou do profissional que se sobrepõem ao período.
     *
     * @param profissionalId profissional
     * @param inicio início do período
     * @param fim fim do período
     * @return bloqueios aplicáveis
     */
    @Query("select b from BloqueioAgenda b left join b.profissional p"
            + " where (p is null or p.id = :profissionalId)"
            + " and b.inicio < :fim and b.fim > :inicio")
    List<BloqueioAgenda> findAplicaveisNoPeriodo(@Param("profissionalId") Long profissionalId,
            @Param("inicio") LocalDateTime inicio, @Param("fim") LocalDateTime fim);

    /**
     * Lista os bloqueios que se sobrepõem ao período: os gerais e, se informado, os do profissional.
     *
     * @param inicio início do período
     * @param fim fim do período
     * @param profissionalId filtro opcional de profissional (bloqueios gerais sempre entram)
     * @return bloqueios aplicáveis, ordenados por início
     */
    @Query("select b from BloqueioAgenda b left join b.profissional p"
            + " where b.inicio < :fim and b.fim > :inicio"
            + " and (:profissionalId is null or p is null or p.id = :profissionalId)"
            + " order by b.inicio asc, b.id asc")
    List<BloqueioAgenda> findNoPeriodo(@Param("inicio") LocalDateTime inicio, @Param("fim") LocalDateTime fim,
            @Param("profissionalId") Long profissionalId);
}

package com.plataforma.agendamento.application.relatorio;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Faturamento e volume de agendamentos consolidados para um único dia dentro do relatório.
 *
 * @param data dia de referência
 * @param totalAgendamentos total de agendamentos do dia
 * @param concluidos agendamentos concluídos no dia
 * @param agendados agendamentos ativos (ainda a realizar) no dia
 * @param faturamentoRealizado receita de atendimentos concluídos
 * @param faturamentoPrevisto receita de atendimentos agendados e concluídos
 */
public record FaturamentoDia(
        LocalDate data,
        long totalAgendamentos,
        long concluidos,
        long agendados,
        BigDecimal faturamentoRealizado,
        BigDecimal faturamentoPrevisto) {
}

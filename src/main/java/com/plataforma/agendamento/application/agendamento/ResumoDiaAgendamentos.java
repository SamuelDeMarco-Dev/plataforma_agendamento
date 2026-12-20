package com.plataforma.agendamento.application.agendamento;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Resumo consolidado dos agendamentos de um dia.
 *
 * @param data data de referência
 * @param total total de agendamentos no dia
 * @param agendados quantidade com status {@code AGENDADO}
 * @param concluidos quantidade com status {@code CONCLUIDO}
 * @param cancelados quantidade com status {@code CANCELADO}
 * @param naoCompareceram quantidade com status {@code NAO_COMPARECEU}
 * @param receitaPrevista soma dos valores dos agendamentos {@code AGENDADO} e {@code CONCLUIDO}
 * @param receitaRealizada soma dos valores dos agendamentos {@code CONCLUIDO}
 */
public record ResumoDiaAgendamentos(LocalDate data, long total, long agendados, long concluidos,
        long cancelados, long naoCompareceram, BigDecimal receitaPrevista, BigDecimal receitaRealizada) {
}

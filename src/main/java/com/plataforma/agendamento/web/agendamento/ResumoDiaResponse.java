package com.plataforma.agendamento.web.agendamento;

import com.plataforma.agendamento.application.agendamento.ResumoDiaAgendamentos;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Resumo diário de agendamentos na API administrativa.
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
public record ResumoDiaResponse(LocalDate data, long total, long agendados, long concluidos,
        long cancelados, long naoCompareceram, BigDecimal receitaPrevista, BigDecimal receitaRealizada) {

    /**
     * Converte o resumo da camada de aplicação.
     *
     * @param resumo resumo consolidado
     * @return resposta da API
     */
    public static ResumoDiaResponse de(ResumoDiaAgendamentos resumo) {
        return new ResumoDiaResponse(resumo.data(), resumo.total(), resumo.agendados(), resumo.concluidos(),
                resumo.cancelados(), resumo.naoCompareceram(), resumo.receitaPrevista(),
                resumo.receitaRealizada());
    }
}

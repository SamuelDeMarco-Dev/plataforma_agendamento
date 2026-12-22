package com.plataforma.agendamento.application.relatorio;

import java.math.BigDecimal;

/**
 * Consolidação de demanda e receita por serviço no período analisado.
 *
 * @param servicoId identificador do serviço
 * @param servicoNome nome do serviço
 * @param quantidade total de agendamentos do serviço no período
 * @param concluidos agendamentos concluídos do serviço no período
 * @param faturamentoRealizado receita realizada (concluídos)
 * @param faturamentoPrevisto receita prevista (agendados + concluídos)
 * @param participacaoPercentual percentual sobre o total de agendamentos do período
 */
public record ServicoProcurado(
        Long servicoId,
        String servicoNome,
        long quantidade,
        long concluidos,
        BigDecimal faturamentoRealizado,
        BigDecimal faturamentoPrevisto,
        BigDecimal participacaoPercentual) {
}

package com.plataforma.agendamento.application.relatorio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Relatório consolidado de agendamentos, faturamento, taxas, serviços e clientes recorrentes em um período.
 *
 * @param dataInicio data inicial do período (inclusive)
 * @param dataFim data final do período (inclusive)
 * @param totalAgendamentos total de agendamentos no período
 * @param agendados agendamentos ativos (previstos)
 * @param concluidos agendamentos concluídos
 * @param cancelados agendamentos cancelados
 * @param naoCompareceram agendamentos marcados como não compareceu (faltas)
 * @param faturamentoRealizado receita realizada (concluídos)
 * @param faturamentoPrevisto receita prevista total (agendados + concluídos)
 * @param faturamentoARealizar receita ainda em aberto (agendados)
 * @param ticketMedio valor médio por atendimento concluído
 * @param taxaFaltas percentual de faltas sobre o total de agendamentos
 * @param taxaCancelamentos percentual de cancelamentos sobre o total de agendamentos
 * @param taxaConclusao percentual de atendimentos concluídos sobre o total
 * @param totalClientesUnicos quantidade de clientes distintos no período
 * @param taxaRecorrencia percentual de clientes recorrentes (2+ agendamentos) sobre os clientes únicos
 * @param faturamentoPorDia evolução diária do faturamento no período
 * @param servicosMaisProcurados ranking de serviços mais procurados
 * @param clientesRecorrentes ranking de clientes com 2 ou mais agendamentos no período
 */
public record RelatorioPeriodo(
        LocalDate dataInicio,
        LocalDate dataFim,
        long totalAgendamentos,
        long agendados,
        long concluidos,
        long cancelados,
        long naoCompareceram,
        BigDecimal faturamentoRealizado,
        BigDecimal faturamentoPrevisto,
        BigDecimal faturamentoARealizar,
        BigDecimal ticketMedio,
        BigDecimal taxaFaltas,
        BigDecimal taxaCancelamentos,
        BigDecimal taxaConclusao,
        long totalClientesUnicos,
        BigDecimal taxaRecorrencia,
        List<FaturamentoDia> faturamentoPorDia,
        List<ServicoProcurado> servicosMaisProcurados,
        List<ClienteRecorrente> clientesRecorrentes) {
}

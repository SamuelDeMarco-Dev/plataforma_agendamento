package com.plataforma.agendamento.application.relatorio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Dados consolidados de um cliente recorrente (2 ou mais agendamentos no período).
 *
 * @param clienteId identificador do cliente
 * @param clienteNome nome do cliente
 * @param clienteTelefone telefone/WhatsApp do cliente
 * @param totalAgendamentos total de agendamentos no período
 * @param concluidos atendimentos concluídos
 * @param cancelados atendimentos cancelados
 * @param faltas atendimentos marcados como não compareceu
 * @param valorGasto soma do valor dos atendimentos concluídos
 * @param ultimoAgendamento data/hora do agendamento mais recente no período
 */
public record ClienteRecorrente(
        Long clienteId,
        String clienteNome,
        String clienteTelefone,
        long totalAgendamentos,
        long concluidos,
        long cancelados,
        long faltas,
        BigDecimal valorGasto,
        LocalDateTime ultimoAgendamento) {
}

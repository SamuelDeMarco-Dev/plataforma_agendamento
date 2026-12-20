package com.plataforma.agendamento.application.agendamento;

import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import java.time.LocalDate;

/**
 * Filtros opcionais para listagem de agendamentos.
 *
 * @param data dia específico (mutuamente exclusivo com {@code dataInicio}/{@code dataFim})
 * @param dataInicio início do período (inclusivo)
 * @param dataFim fim do período (inclusivo)
 * @param profissionalId identificador do profissional
 * @param status status do agendamento
 */
public record FiltroAgendamento(LocalDate data, LocalDate dataInicio, LocalDate dataFim,
        Long profissionalId, StatusAgendamento status) {
}

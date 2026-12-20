package com.plataforma.agendamento.web.bloqueio;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

/**
 * Dados de entrada para criar ou atualizar um bloqueio de agenda.
 *
 * @param profissionalId profissional afetado, ou {@code null} para bloqueio geral
 * @param inicio data e hora de início do bloqueio
 * @param fim data e hora de fim do bloqueio (posterior ao início)
 * @param motivo motivo do bloqueio (folga, feriado, férias etc.)
 */
public record BloqueioAgendaRequest(
        Long profissionalId,
        @NotNull LocalDateTime inicio,
        @NotNull LocalDateTime fim,
        @NotBlank @Size(max = 200) String motivo) {
}

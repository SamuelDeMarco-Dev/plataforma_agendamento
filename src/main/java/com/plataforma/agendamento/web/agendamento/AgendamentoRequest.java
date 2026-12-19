package com.plataforma.agendamento.web.agendamento;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * Dados para criar um agendamento.
 *
 * @param clienteId cliente
 * @param profissionalId profissional
 * @param servicoId serviço
 * @param inicio data e hora de início
 */
public record AgendamentoRequest(@NotNull Long clienteId, @NotNull Long profissionalId, @NotNull Long servicoId,
        @NotNull LocalDateTime inicio) {
}

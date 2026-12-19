package com.plataforma.agendamento.web.agendamento;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * Dados para remarcar um agendamento.
 *
 * @param inicio nova data e hora de início
 */
public record RemarcacaoRequest(@NotNull LocalDateTime inicio) {
}

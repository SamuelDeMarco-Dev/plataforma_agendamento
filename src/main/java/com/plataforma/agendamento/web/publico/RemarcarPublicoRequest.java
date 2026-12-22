package com.plataforma.agendamento.web.publico;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * Dados para remarcação de agendamento via link público de autoatendimento.
 *
 * @param inicio nova data e hora de início
 */
public record RemarcarPublicoRequest(
        @NotNull(message = "Informe a nova data e hora de início")
        LocalDateTime inicio) {
}

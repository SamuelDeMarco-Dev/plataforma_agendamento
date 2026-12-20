package com.plataforma.agendamento.web.bloqueio;

import com.plataforma.agendamento.domain.bloqueio.BloqueioAgenda;
import java.time.LocalDateTime;

/**
 * Representação de um bloqueio de agenda na API.
 *
 * @param id identificador
 * @param profissionalId profissional afetado, ou {@code null} em bloqueio geral
 * @param inicio início do bloqueio
 * @param fim fim do bloqueio
 * @param motivo motivo do bloqueio
 */
public record BloqueioAgendaResponse(
        Long id,
        Long profissionalId,
        LocalDateTime inicio,
        LocalDateTime fim,
        String motivo) {

    /**
     * Converte a entidade para DTO de resposta.
     *
     * @param bloqueio entidade de bloqueio
     * @return resposta
     */
    public static BloqueioAgendaResponse de(BloqueioAgenda bloqueio) {
        Long profissionalId = bloqueio.getProfissional() != null ? bloqueio.getProfissional().getId() : null;
        return new BloqueioAgendaResponse(bloqueio.getId(), profissionalId,
                bloqueio.getInicio(), bloqueio.getFim(), bloqueio.getMotivo());
    }
}

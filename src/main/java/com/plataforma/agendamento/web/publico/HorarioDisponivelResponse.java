package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.application.disponibilidade.HorarioDisponivel;
import java.time.LocalDateTime;

/**
 * Slot livre na API pública.
 *
 * @param inicio início
 * @param fim fim
 * @param profissionalId profissional
 * @param profissionalNome nome do profissional
 */
public record HorarioDisponivelResponse(LocalDateTime inicio, LocalDateTime fim, Long profissionalId,
        String profissionalNome) {

    /**
     * Converte o slot em resposta.
     *
     * @param h slot
     * @return resposta
     */
    public static HorarioDisponivelResponse de(HorarioDisponivel h) {
        return new HorarioDisponivelResponse(h.inicio(), h.fim(), h.profissionalId(), h.profissionalNome());
    }
}

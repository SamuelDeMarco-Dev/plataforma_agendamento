package com.plataforma.agendamento.web.dto;

import com.plataforma.agendamento.domain.HorarioAtendimento;
import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Representação de um horário de atendimento na API.
 *
 * @param id identificador
 * @param diaSemana dia da semana
 * @param inicio início
 * @param fim fim
 */
public record HorarioResponse(Long id, DayOfWeek diaSemana, LocalTime inicio, LocalTime fim) {

    /**
     * Converte a entidade em resposta.
     *
     * @param h horário
     * @return resposta
     */
    public static HorarioResponse de(HorarioAtendimento h) {
        return new HorarioResponse(h.getId(), h.getDiaSemana(), h.getInicio(), h.getFim());
    }
}

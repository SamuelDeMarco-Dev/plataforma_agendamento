package com.plataforma.agendamento.application.agendamento.regra;

import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import java.time.LocalDateTime;

/**
 * Dados de um agendamento (novo ou remarcação) submetidos às regras.
 *
 * @param profissional profissional do atendimento
 * @param servico serviço a ser prestado
 * @param inicio início proposto
 * @param fim fim calculado pela duração do serviço
 * @param ignorarAgendamentoId agendamento a desconsiderar em conflitos (remarcação), ou {@code null}
 */
public record ContextoAgendamento(Profissional profissional, Servico servico, LocalDateTime inicio,
        LocalDateTime fim, Long ignorarAgendamentoId) {

    /**
     * Cria o contexto calculando o fim pela duração do serviço.
     *
     * @param profissional profissional
     * @param servico serviço
     * @param inicio início proposto
     * @param ignorarAgendamentoId agendamento a ignorar, ou {@code null}
     * @return contexto
     */
    public static ContextoAgendamento de(Profissional profissional, Servico servico, LocalDateTime inicio,
            Long ignorarAgendamentoId) {
        return new ContextoAgendamento(profissional, servico, inicio,
                Agendamento.calcularFim(inicio, servico), ignorarAgendamentoId);
    }
}

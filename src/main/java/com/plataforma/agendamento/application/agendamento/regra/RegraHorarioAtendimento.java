package com.plataforma.agendamento.application.agendamento.regra;

import com.plataforma.agendamento.application.agendamento.RegraAgendamentoException;
import com.plataforma.agendamento.infrastructure.HorarioAtendimentoRepository;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * O atendimento deve caber, no mesmo dia, em um horário de atendimento do profissional.
 */
@Component
@Order(4)
public class RegraHorarioAtendimento implements RegraAgendamento {

    private final HorarioAtendimentoRepository horarios;

    /**
     * Cria a regra.
     *
     * @param horarios repositório de horários de atendimento
     */
    public RegraHorarioAtendimento(HorarioAtendimentoRepository horarios) {
        this.horarios = horarios;
    }

    @Override
    public void validar(ContextoAgendamento contexto) {
        if (!dentroDoAtendimento(contexto)) {
            throw new RegraAgendamentoException("Fora do horário de atendimento do profissional");
        }
    }

    private boolean dentroDoAtendimento(ContextoAgendamento c) {
        if (!c.inicio().toLocalDate().equals(c.fim().toLocalDate())) {
            return false;
        }
        return horarios.findByProfissionalIdOrderByDiaSemanaAscInicioAsc(c.profissional().getId()).stream()
                .anyMatch(h -> h.getDiaSemana() == c.inicio().getDayOfWeek()
                        && !c.inicio().toLocalTime().isBefore(h.getInicio())
                        && !c.fim().toLocalTime().isAfter(h.getFim()));
    }
}

package com.plataforma.agendamento.application.agendamento.regra;

import com.plataforma.agendamento.application.agendamento.ConflitoAgendamentoException;
import com.plataforma.agendamento.infrastructure.bloqueio.BloqueioAgendaRepository;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Recusa agendamentos e remarcações que se sobreponham a um bloqueio geral ou do profissional.
 */
@Component
@Order(6)
public class RegraBloqueioAgenda implements RegraAgendamento {

    private final BloqueioAgendaRepository bloqueios;

    /**
     * Cria a regra.
     *
     * @param bloqueios repositório de bloqueios de agenda
     */
    public RegraBloqueioAgenda(BloqueioAgendaRepository bloqueios) {
        this.bloqueios = bloqueios;
    }

    @Override
    public void validar(ContextoAgendamento c) {
        if (bloqueios.existeBloqueio(c.profissional().getId(), c.inicio(), c.fim())) {
            throw new ConflitoAgendamentoException("Horário indisponível devido a bloqueio de agenda");
        }
    }
}

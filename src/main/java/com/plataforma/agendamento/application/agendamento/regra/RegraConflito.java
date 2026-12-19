package com.plataforma.agendamento.application.agendamento.regra;

import com.plataforma.agendamento.application.agendamento.ConflitoAgendamentoException;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Não pode haver sobreposição com outro agendamento ativo do profissional.
 */
@Component
@Order(5)
public class RegraConflito implements RegraAgendamento {

    private final AgendamentoRepository agendamentos;

    /**
     * Cria a regra.
     *
     * @param agendamentos repositório de agendamentos
     */
    public RegraConflito(AgendamentoRepository agendamentos) {
        this.agendamentos = agendamentos;
    }

    @Override
    public void validar(ContextoAgendamento c) {
        Long profissionalId = c.profissional().getId();
        boolean conflito = c.ignorarAgendamentoId() == null
                ? agendamentos.existeSobreposicao(profissionalId, StatusAgendamento.AGENDADO, c.inicio(), c.fim())
                : agendamentos.existeSobreposicaoExceto(profissionalId, StatusAgendamento.AGENDADO, c.inicio(),
                        c.fim(), c.ignorarAgendamentoId());
        if (conflito) {
            throw new ConflitoAgendamentoException();
        }
    }
}

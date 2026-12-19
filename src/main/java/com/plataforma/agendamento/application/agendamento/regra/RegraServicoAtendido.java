package com.plataforma.agendamento.application.agendamento.regra;

import com.plataforma.agendamento.application.agendamento.RegraAgendamentoException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * O profissional deve atender o serviço solicitado.
 */
@Component
@Order(3)
public class RegraServicoAtendido implements RegraAgendamento {

    @Override
    public void validar(ContextoAgendamento contexto) {
        if (!contexto.profissional().getServicoIds().contains(contexto.servico().getId())) {
            throw new RegraAgendamentoException("Profissional não atende o serviço informado");
        }
    }
}

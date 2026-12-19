package com.plataforma.agendamento.application.agendamento.regra;

import com.plataforma.agendamento.application.agendamento.RegraAgendamentoException;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * O início deve ser posterior ao instante atual.
 */
@Component
@Order(1)
public class RegraNaoPassado implements RegraAgendamento {

    private final Clock clock;

    /**
     * Cria a regra.
     *
     * @param clock relógio
     */
    public RegraNaoPassado(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void validar(ContextoAgendamento contexto) {
        if (!contexto.inicio().isAfter(LocalDateTime.now(clock))) {
            throw new RegraAgendamentoException("Não é possível agendar no passado");
        }
    }
}

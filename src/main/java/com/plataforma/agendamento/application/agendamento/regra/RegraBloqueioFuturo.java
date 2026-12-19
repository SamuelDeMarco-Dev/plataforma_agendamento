package com.plataforma.agendamento.application.agendamento.regra;

import com.plataforma.agendamento.application.agendamento.RegraAgendamentoException;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Bloqueia agendamentos além da antecedência máxima configurada
 * ({@code app.agendamento.antecedencia-maxima-dias}, padrão 36500 dias).
 */
@Component
@Order(2)
public class RegraBloqueioFuturo implements RegraAgendamento {

    private final Clock clock;
    private final long antecedenciaMaximaDias;

    /**
     * Cria a regra.
     *
     * @param clock relógio
     * @param antecedenciaMaximaDias antecedência máxima em dias
     */
    public RegraBloqueioFuturo(Clock clock,
            @Value("${app.agendamento.antecedencia-maxima-dias:36500}") long antecedenciaMaximaDias) {
        this.clock = clock;
        this.antecedenciaMaximaDias = antecedenciaMaximaDias;
    }

    @Override
    public void validar(ContextoAgendamento contexto) {
        if (contexto.inicio().isAfter(LocalDateTime.now(clock).plusDays(antecedenciaMaximaDias))) {
            throw new RegraAgendamentoException(
                    "Agendamento excede a antecedência máxima de " + antecedenciaMaximaDias + " dias");
        }
    }
}

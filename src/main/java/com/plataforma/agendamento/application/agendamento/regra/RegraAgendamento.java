package com.plataforma.agendamento.application.agendamento.regra;

/**
 * Regra de negócio de agendamento. Implementações são aplicadas em cadeia (ordem de {@code @Order}).
 */
public interface RegraAgendamento {

    /**
     * Valida o agendamento.
     *
     * @param contexto dados do agendamento
     * @throws com.plataforma.agendamento.application.agendamento.RegraAgendamentoException se violar a regra
     * @throws com.plataforma.agendamento.application.agendamento.ConflitoAgendamentoException se houver conflito
     */
    void validar(ContextoAgendamento contexto);
}

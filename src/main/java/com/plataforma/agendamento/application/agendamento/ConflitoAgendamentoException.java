package com.plataforma.agendamento.application.agendamento;

/**
 * Lançada quando o horário se sobrepõe a outro agendamento ativo do profissional.
 */
public class ConflitoAgendamentoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     */
    public ConflitoAgendamentoException() {
        super("Horário conflita com outro agendamento do profissional");
    }
}

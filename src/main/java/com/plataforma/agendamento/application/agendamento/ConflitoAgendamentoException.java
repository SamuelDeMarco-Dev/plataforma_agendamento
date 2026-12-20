package com.plataforma.agendamento.application.agendamento;

/**
 * Lançada quando o horário conflita com outro agendamento ativo ou com um bloqueio de agenda.
 */
public class ConflitoAgendamentoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção com a mensagem padrão de sobreposição entre agendamentos.
     */
    public ConflitoAgendamentoException() {
        super("Horário conflita com outro agendamento do profissional");
    }

    /**
     * Cria a exceção com mensagem específica.
     *
     * @param mensagem descrição do conflito
     */
    public ConflitoAgendamentoException(String mensagem) {
        super(mensagem);
    }
}

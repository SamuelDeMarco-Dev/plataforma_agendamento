package com.plataforma.agendamento.application.agendamento;

/**
 * Lançada quando o agendamento viola uma regra de negócio (horário fora do atendimento,
 * serviço não atendido, data no passado, referência inexistente).
 */
public class RegraAgendamentoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     *
     * @param mensagem descrição da regra violada
     */
    public RegraAgendamentoException(String mensagem) {
        super(mensagem);
    }
}

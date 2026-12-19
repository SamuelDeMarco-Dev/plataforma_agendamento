package com.plataforma.agendamento.application.agendamento;

import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;

/**
 * Lançada quando a operação não é permitida no status atual do agendamento.
 */
public class TransicaoStatusInvalidaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     *
     * @param operacao operação tentada
     * @param atual status atual
     */
    public TransicaoStatusInvalidaException(String operacao, StatusAgendamento atual) {
        super("Não é possível " + operacao + " um agendamento com status " + atual);
    }
}

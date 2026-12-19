package com.plataforma.agendamento.application.agendamento;

/**
 * Lançada quando o agendamento não existe.
 */
public class AgendamentoNaoEncontradoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     *
     * @param id id procurado
     */
    public AgendamentoNaoEncontradoException(Long id) {
        super("Agendamento não encontrado: " + id);
    }
}

package com.plataforma.agendamento.application.cliente;

/**
 * O agendamento já pertence à conta Google de outra pessoa e não pode ser adicionado a esta conta.
 */
public class AgendamentoDeOutraContaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     */
    public AgendamentoDeOutraContaException() {
        super("Este agendamento já está vinculado a outra conta.");
    }
}

package com.plataforma.agendamento.application.bloqueio;

/**
 * Lançada quando um bloqueio de agenda não é encontrado.
 */
public class BloqueioAgendaNaoEncontradoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     *
     * @param id identificador buscado
     */
    public BloqueioAgendaNaoEncontradoException(Long id) {
        super("Bloqueio de agenda não encontrado: " + id);
    }
}

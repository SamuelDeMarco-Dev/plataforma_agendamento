package com.plataforma.agendamento.application.cliente;

/**
 * Lançada quando o cliente solicitado não existe.
 */
public class ClienteNaoEncontradoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     *
     * @param id id não encontrado
     */
    public ClienteNaoEncontradoException(Long id) {
        super("Cliente não encontrado: " + id);
    }
}

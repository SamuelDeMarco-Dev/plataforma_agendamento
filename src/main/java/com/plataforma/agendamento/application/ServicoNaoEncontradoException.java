package com.plataforma.agendamento.application;

/**
 * Lançada quando um serviço não existe.
 */
public class ServicoNaoEncontradoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção para o id informado.
     *
     * @param id id procurado
     */
    public ServicoNaoEncontradoException(Long id) {
        super("Serviço não encontrado: " + id);
    }
}

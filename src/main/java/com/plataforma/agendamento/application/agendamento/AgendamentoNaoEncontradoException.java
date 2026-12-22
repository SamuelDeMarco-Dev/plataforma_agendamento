package com.plataforma.agendamento.application.agendamento;

/**
 * Lançada quando o agendamento não existe.
 */
public class AgendamentoNaoEncontradoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção para busca por id.
     *
     * @param id id procurado
     */
    public AgendamentoNaoEncontradoException(Long id) {
        super("Agendamento não encontrado: " + id);
    }

    /**
     * Cria a exceção com mensagem personalizada (ex.: busca por token sem ecoar o valor).
     *
     * @param mensagem mensagem de erro
     */
    public AgendamentoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}

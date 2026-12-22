package com.plataforma.agendamento.application.auth;

/**
 * Operação inválida na gestão de administradores (e-mail inválido, remoção do dono etc.).
 */
public class AdminInvalidoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     *
     * @param mensagem explicação em português
     */
    public AdminInvalidoException(String mensagem) {
        super(mensagem);
    }
}

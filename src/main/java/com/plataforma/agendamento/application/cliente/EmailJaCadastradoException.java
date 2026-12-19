package com.plataforma.agendamento.application.cliente;

/**
 * Lançada quando o e-mail já pertence a outro cliente.
 */
public class EmailJaCadastradoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     *
     * @param email e-mail duplicado
     */
    public EmailJaCadastradoException(String email) {
        super("E-mail já cadastrado: " + email);
    }
}

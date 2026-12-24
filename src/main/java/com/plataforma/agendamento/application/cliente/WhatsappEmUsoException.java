package com.plataforma.agendamento.application.cliente;

/**
 * O WhatsApp informado já pertence a outra conta de cliente.
 */
public class WhatsappEmUsoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     */
    public WhatsappEmUsoException() {
        super("Este WhatsApp já está vinculado a outra conta.");
    }
}

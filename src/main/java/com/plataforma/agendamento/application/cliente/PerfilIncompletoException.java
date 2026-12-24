package com.plataforma.agendamento.application.cliente;

/**
 * A conta Google ainda não tem perfil de cliente (nome e WhatsApp) para receber agendamentos.
 */
public class PerfilIncompletoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Cria a exceção.
     */
    public PerfilIncompletoException() {
        super("Complete seu perfil (nome e WhatsApp) em Meus agendamentos antes de adicionar agendamentos.");
    }
}

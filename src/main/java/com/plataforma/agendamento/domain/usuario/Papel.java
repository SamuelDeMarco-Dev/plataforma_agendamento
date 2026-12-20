package com.plataforma.agendamento.domain.usuario;

/**
 * Papel de acesso de um usuário.
 */
public enum Papel {
    /** Administra cadastros (serviços, profissionais, clientes). */
    ADMIN,
    /** Usuário comum, sem acesso administrativo. */
    CLIENTE
}

package com.plataforma.agendamento.domain.usuario;

/**
 * Papel de acesso de um usuário.
 */
public enum Papel {
    /** Administra cadastros (serviços, profissionais, clientes). */
    ADMIN,
    /** Cliente que consulta e gerencia agendamentos. */
    CLIENTE
}

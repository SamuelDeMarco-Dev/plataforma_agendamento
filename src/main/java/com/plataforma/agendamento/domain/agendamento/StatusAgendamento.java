package com.plataforma.agendamento.domain.agendamento;

/**
 * Situação de um agendamento.
 */
public enum StatusAgendamento {
    /** Ativo: ocupa a agenda do profissional. */
    AGENDADO,
    /** Cancelado: libera o horário. */
    CANCELADO,
    /** Concluído: atendimento realizado. */
    CONCLUIDO,
    /** Não compareceu: cliente faltou ao atendimento. */
    NAO_COMPARECEU
}

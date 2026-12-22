package com.plataforma.agendamento.domain.notificacao;

/**
 * Tipo de notificação enviada ao cliente.
 */
public enum TipoNotificacao {
    /** Confirmação do agendamento. */
    CONFIRMACAO,
    /** Lembrete 24h antes do horário. */
    LEMBRETE
}

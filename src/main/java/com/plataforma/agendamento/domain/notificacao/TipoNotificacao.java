package com.plataforma.agendamento.domain.notificacao;

/**
 * Tipo de notificação enviada por WhatsApp.
 */
public enum TipoNotificacao {
    /** Confirmação do agendamento enviada ao cliente. */
    CONFIRMACAO,
    /** Lembrete 24h antes do horário enviado ao cliente. */
    LEMBRETE,
    /** Aviso de novo agendamento enviado ao WhatsApp do estabelecimento. */
    AVISO_DONO
}

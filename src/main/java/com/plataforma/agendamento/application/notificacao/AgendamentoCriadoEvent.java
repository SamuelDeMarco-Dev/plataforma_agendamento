package com.plataforma.agendamento.application.notificacao;

/**
 * Evento publicado quando um agendamento é criado.
 *
 * @param agendamentoId identificador do agendamento
 */
public record AgendamentoCriadoEvent(Long agendamentoId) {
}

package com.plataforma.agendamento.infrastructure.notificacao;

import com.plataforma.agendamento.domain.notificacao.NotificacaoWhatsApp;
import com.plataforma.agendamento.domain.notificacao.TipoNotificacao;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório do registro de notificações.
 */
public interface NotificacaoWhatsAppRepository extends JpaRepository<NotificacaoWhatsApp, Long> {

    /**
     * Indica se a notificação já foi enviada.
     *
     * @param agendamentoId agendamento
     * @param tipo tipo da notificação
     * @return {@code true} se já existe registro
     */
    boolean existsByAgendamentoIdAndTipo(Long agendamentoId, TipoNotificacao tipo);
}

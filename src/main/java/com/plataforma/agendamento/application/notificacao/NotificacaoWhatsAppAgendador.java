package com.plataforma.agendamento.application.notificacao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Gatilhos do envio automático: confirmação após criar o agendamento e job periódico de lembretes.
 */
@Component
public class NotificacaoWhatsAppAgendador {

    private static final Logger LOG = LoggerFactory.getLogger(NotificacaoWhatsAppAgendador.class);

    private final NotificacaoWhatsAppService service;

    /**
     * Cria o agendador.
     *
     * @param service serviço de notificações
     */
    public NotificacaoWhatsAppAgendador(NotificacaoWhatsAppService service) {
        this.service = service;
    }

    /**
     * Envia a confirmação ao cliente e o aviso ao estabelecimento depois que o agendamento foi persistido.
     *
     * @param evento agendamento criado
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void aoCriar(AgendamentoCriadoEvent evento) {
        if (!service.automaticoAtivo()) {
            return;
        }
        try {
            service.enviarConfirmacao(evento.agendamentoId());
        } catch (RuntimeException ex) {
            LOG.warn("Confirmação automática falhou: {}", ex.getMessage());
        }
        try {
            service.enviarAvisoDono(evento.agendamentoId());
        } catch (RuntimeException ex) {
            LOG.warn("Aviso automático ao estabelecimento falhou: {}", ex.getMessage());
        }
    }

    /**
     * Job periódico dos lembretes de 24h.
     */
    @Scheduled(fixedDelayString = "${app.whatsapp.intervalo-lembrete-ms:900000}",
            initialDelayString = "${app.whatsapp.intervalo-lembrete-ms:900000}")
    public void lembretes() {
        try {
            int enviados = service.enviarLembretes();
            if (enviados > 0) {
                LOG.info("Lembretes de WhatsApp enviados: {}", enviados);
            }
        } catch (RuntimeException ex) {
            LOG.warn("Job de lembretes falhou: {}", ex.getMessage());
        }
    }
}

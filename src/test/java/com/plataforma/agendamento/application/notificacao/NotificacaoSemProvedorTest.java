package com.plataforma.agendamento.application.notificacao;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Por padrão (sem WHATSAPP_TOKEN/WHATSAPP_PHONE_ID) o envio automático fica desligado.
 */
@SpringBootTest
@ActiveProfiles("test")
class NotificacaoSemProvedorTest {

    @Autowired
    private NotificacaoWhatsAppService service;

    @Autowired
    private NotificacaoWhatsAppAgendador agendador;

    @Test
    void automaticoDesligadoPorPadrao() {
        assertThat(service.automaticoAtivo()).isFalse();
        assertThat(service.enviarConfirmacao(1L)).isFalse();
        assertThat(service.enviarAvisoDono(1L)).isFalse();
        assertThat(service.enviarLembretes()).isZero();
        agendador.aoCriar(new AgendamentoCriadoEvent(1L));
        agendador.lembretes();
    }
}

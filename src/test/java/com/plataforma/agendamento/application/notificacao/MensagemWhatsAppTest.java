package com.plataforma.agendamento.application.notificacao;

import static org.assertj.core.api.Assertions.assertThat;

import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import com.plataforma.agendamento.domain.notificacao.TipoNotificacao;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MensagemWhatsAppTest {

    private final Estabelecimento estabelecimento = new Estabelecimento("Studio Ana", "America/Sao_Paulo");
    private final Agendamento agendamento = new Agendamento(
            new Cliente("Maria", null, "(49) 99931-3662"),
            new Profissional("Bia", "bia@ex.com", true, Set.of()),
            new Servico("Corte", null, 30, new BigDecimal("50.00"), true),
            LocalDateTime.of(2099, 1, 5, 9, 30));

    @Test
    void renderizaVariaveisDoModelo() {
        String texto = MensagemWhatsApp.renderizar(
                "{cliente}|{servico}|{profissional}|{data}|{hora}|{estabelecimento}|{link}",
                agendamento, estabelecimento);
        assertThat(texto).isEqualTo(
                "Maria|Corte|Bia|05/01/2099|09:30|Studio Ana|/agendamento/" + agendamento.getTokenPublico());

        String comBase = MensagemWhatsApp.renderizar("{link}", agendamento, estabelecimento,
                "https://agenda.exemplo.com/");
        assertThat(comBase).isEqualTo("https://agenda.exemplo.com/agendamento/" + agendamento.getTokenPublico());
    }

    @Test
    void modelosPadraoIncluemLinkDeAutoatendimento() {
        String linkEsperado = "/agendamento/" + agendamento.getTokenPublico();
        assertThat(MensagemWhatsApp.texto(TipoNotificacao.CONFIRMACAO, agendamento, estabelecimento))
                .contains(linkEsperado);
        assertThat(MensagemWhatsApp.texto(TipoNotificacao.LEMBRETE, agendamento, estabelecimento,
                "https://agenda.chimbadev.tech"))
                .contains("https://agenda.chimbadev.tech" + linkEsperado);
    }

    @Test
    void usaModeloPadraoQuandoNaoConfigurado() {
        assertThat(MensagemWhatsApp.modelo(estabelecimento, TipoNotificacao.CONFIRMACAO))
                .isEqualTo(MensagemWhatsApp.MODELO_CONFIRMACAO);
        assertThat(MensagemWhatsApp.modelo(estabelecimento, TipoNotificacao.LEMBRETE))
                .isEqualTo(MensagemWhatsApp.MODELO_LEMBRETE);
        assertThat(MensagemWhatsApp.modelo(estabelecimento, TipoNotificacao.AVISO_DONO))
                .isEqualTo(MensagemWhatsApp.MODELO_AVISO_DONO);
        assertThat(MensagemWhatsApp.texto(TipoNotificacao.AVISO_DONO, agendamento, estabelecimento))
                .contains("Studio Ana", "Maria", "Corte", "Bia", "05/01/2099", "09:30");
    }

    @Test
    void usaModeloConfigurado() {
        estabelecimento.atualizarMensagens("Oi {cliente}", "  ");
        assertThat(MensagemWhatsApp.texto(TipoNotificacao.CONFIRMACAO, agendamento, estabelecimento))
                .isEqualTo("Oi Maria");
        assertThat(MensagemWhatsApp.modelo(estabelecimento, TipoNotificacao.LEMBRETE))
                .isEqualTo(MensagemWhatsApp.MODELO_LEMBRETE);
    }

    @Test
    void normalizaTelefoneEGeraLink() {
        assertThat(MensagemWhatsApp.telefoneInternacional("(49) 99931-3662")).isEqualTo("5549999313662");
        assertThat(MensagemWhatsApp.telefoneInternacional("+5549999313662")).isEqualTo("5549999313662");
        assertThat(MensagemWhatsApp.telefoneInternacional("abc")).isNull();
        assertThat(MensagemWhatsApp.telefoneInternacional(null)).isNull();
        assertThat(MensagemWhatsApp.link("(49) 99931-3662", "Olá, tudo bem?"))
                .isEqualTo("https://wa.me/5549999313662?text=Ol%C3%A1%2C%20tudo%20bem%3F");
        assertThat(MensagemWhatsApp.link(null, "x")).isNull();
    }
}

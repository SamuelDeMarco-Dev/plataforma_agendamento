package com.plataforma.agendamento.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;

/**
 * Testes unitários dos utilitários de formatação do painel administrativo.
 */
class AdminFormatadorTest {

    private final AdminFormatador fmt = new AdminFormatador();

    @Test
    void formataDiasStatusEClasses() {
        assertThat(fmt.dia(DayOfWeek.MONDAY)).isEqualTo("Segunda-feira");
        assertThat(fmt.dia(DayOfWeek.SUNDAY)).isEqualTo("Domingo");
        assertThat(fmt.dia(null)).isEmpty();

        assertThat(fmt.status(StatusAgendamento.AGENDADO)).isEqualTo("Agendado");
        assertThat(fmt.status(StatusAgendamento.CONCLUIDO)).isEqualTo("Concluído");
        assertThat(fmt.status(StatusAgendamento.CANCELADO)).isEqualTo("Cancelado");
        assertThat(fmt.status(StatusAgendamento.NAO_COMPARECEU)).isEqualTo("Não compareceu");
        assertThat(fmt.status(null)).isEmpty();

        assertThat(fmt.statusClasse(StatusAgendamento.AGENDADO)).isEqualTo("ds-badge-destaque");
        assertThat(fmt.statusClasse(StatusAgendamento.CONCLUIDO)).isEqualTo("ds-badge-sucesso");
        assertThat(fmt.statusClasse(StatusAgendamento.CANCELADO)).isEqualTo("ds-badge-erro");
        assertThat(fmt.statusClasse(StatusAgendamento.NAO_COMPARECEU)).isEqualTo("ds-badge-aviso");
        assertThat(fmt.statusClasse(null)).isEqualTo("ds-badge-neutro");
    }

    @Test
    void whatsappLinkNormalizaParaDigitosComDdi() {
        assertThat(fmt.whatsappLink("(49)999313662")).isEqualTo("https://wa.me/5549999313662");
        assertThat(fmt.whatsappLink("49)999313662")).isEqualTo("https://wa.me/5549999313662");
        assertThat(fmt.whatsappLink("+55 (49) 99931-3662")).isEqualTo("https://wa.me/5549999313662");
        assertThat(fmt.whatsappLink("5549999313662")).isEqualTo("https://wa.me/5549999313662");
        assertThat(fmt.whatsappLink("abc")).isNull();
        assertThat(fmt.whatsappLink(null)).isNull();
    }

    @Test
    void estiloCorDestaqueGeraTokensOuIgnoraValoresInvalidos() {
        assertThat(fmt.estiloCorDestaque(" #7B3F61 "))
                .contains("--cor-destaque:#7b3f61;")
                .contains("--cor-destaque-escura:#62324e;")
                .contains("--cor-destaque-suave:#ede4e9");
        assertThat(fmt.estiloCorDestaque(null)).isNull();
        assertThat(fmt.estiloCorDestaque("   ")).isNull();
        assertThat(fmt.estiloCorDestaque("#fff")).isNull();
        assertThat(fmt.estiloCorDestaque("vermelho")).isNull();
        assertThat(fmt.estiloCorDestaque("#gggggg")).isNull();
    }

    @Test
    void formataMoedaEPercentualDeReceita() {
        assertThat(fmt.moeda(new BigDecimal("125.50"))).contains("125,50");
        assertThat(fmt.moeda(null)).contains("0,00");

        assertThat(fmt.percentual(new BigDecimal("12.5"))).isEqualTo("12,5%");
        assertThat(fmt.percentual(new BigDecimal("33.36"))).isEqualTo("33,4%");
        assertThat(fmt.percentual(null)).isEqualTo("0,0%");

        assertThat(fmt.percentualReceita(new BigDecimal("50"), new BigDecimal("200"))).isEqualTo(25);
        assertThat(fmt.percentualReceita(new BigDecimal("300"), new BigDecimal("200"))).isEqualTo(100);
        assertThat(fmt.percentualReceita(null, new BigDecimal("200"))).isZero();
        assertThat(fmt.percentualReceita(new BigDecimal("50"), BigDecimal.ZERO)).isZero();
    }

    @Test
    void formataContagemSingularEPlural() {
        assertThat(fmt.contagem(0, "item", "itens")).isEqualTo("0 itens");
        assertThat(fmt.contagem(1, "item", "itens")).isEqualTo("1 item");
        assertThat(fmt.contagem(2, "item", "itens")).isEqualTo("2 itens");
        assertThat(fmt.contagem(1, "profissional", "profissionais")).isEqualTo("1 profissional");
        assertThat(fmt.contagem(3, "profissional", "profissionais")).isEqualTo("3 profissionais");
    }

    @Test
    void formataDatasEHorasEmPtBr() {
        LocalDate data = LocalDate.of(2026, 12, 21);
        LocalTime hora = LocalTime.of(9, 5);
        LocalDateTime dataHora = LocalDateTime.of(data, hora);

        assertThat(fmt.data(data)).isEqualTo("21/12/2026");
        assertThat(fmt.data(dataHora)).isEqualTo("21/12/2026");
        assertThat(fmt.data(null)).isEmpty();

        assertThat(fmt.dataCurta(data)).isEqualTo("21/12");
        assertThat(fmt.dataCurta(null)).isEmpty();

        assertThat(fmt.hora(hora)).isEqualTo("09:05");
        assertThat(fmt.hora(dataHora)).isEqualTo("09:05");
        assertThat(fmt.hora(null)).isEmpty();

        assertThat(fmt.dataHora(dataHora)).isEqualTo("21/12/2026 09:05");
        assertThat(fmt.dataHora(null)).isEmpty();

        assertThat(fmt.dataHoraCurta(dataHora)).isEqualTo("21/12 09:05");
        assertThat(fmt.dataHoraCurta(null)).isEmpty();

        assertThat(fmt.isoDataHora(dataHora)).isEqualTo("2026-12-21T09:05");
        assertThat(fmt.isoDataHora(null)).isEmpty();
    }

    @Test
    void extraiNomeDeDiferentesTiposDeAutenticacao() {
        assertThat(fmt.nomeUsuario(null)).isEqualTo("Administrador");

        OAuth2User comNome = mock(OAuth2User.class);
        when(comNome.getAttribute("name")).thenReturn("Maria Admin");
        Authentication authOidcNome = mock(Authentication.class);
        when(authOidcNome.getPrincipal()).thenReturn(comNome);
        assertThat(fmt.nomeUsuario(authOidcNome)).isEqualTo("Maria Admin");

        OAuth2User soEmail = mock(OAuth2User.class);
        when(soEmail.getAttribute("name")).thenReturn(" ");
        when(soEmail.getAttribute("email")).thenReturn("admin@ex.com");
        Authentication authOidcEmail = mock(Authentication.class);
        when(authOidcEmail.getPrincipal()).thenReturn(soEmail);
        assertThat(fmt.nomeUsuario(authOidcEmail)).isEqualTo("admin@ex.com");

        Authentication authComum = mock(Authentication.class);
        when(authComum.getPrincipal()).thenReturn("user");
        when(authComum.getName()).thenReturn("admin-local");
        assertThat(fmt.nomeUsuario(authComum)).isEqualTo("admin-local");

        Authentication authVazio = mock(Authentication.class);
        when(authVazio.getPrincipal()).thenReturn("user");
        when(authVazio.getName()).thenReturn(" ");
        assertThat(fmt.nomeUsuario(authVazio)).isEqualTo("Administrador");
    }

    @Test
    void linkNotificacaoIncluiLinkDeAutoatendimentoComESemUrlPublica() {
        Estabelecimento est = new Estabelecimento("Studio Ana", "America/Sao_Paulo");
        Agendamento ag = new Agendamento(
                new Cliente("Maria", null, "(49) 99931-3662"),
                new Profissional("Bia", "bia@ex.com", true, Set.of()),
                new Servico("Corte", null, 30, new BigDecimal("50.00"), true),
                LocalDateTime.of(2099, 1, 5, 9, 30));

        assertThat(fmt.linkNotificacao(ag, est, "CONFIRMACAO"))
                .contains("%2Fagendamento%2F" + ag.getTokenPublico());

        AdminFormatador comBase = new AdminFormatador("https://agenda.chimbadev.tech");
        assertThat(comBase.linkNotificacao(ag, est, "LEMBRETE"))
                .contains("https%3A%2F%2Fagenda.chimbadev.tech%2Fagendamento%2F" + ag.getTokenPublico());
    }
}

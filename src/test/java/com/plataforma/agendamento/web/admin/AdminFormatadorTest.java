package com.plataforma.agendamento.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import java.math.BigDecimal;
import java.time.DayOfWeek;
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

        assertThat(fmt.statusClasse(StatusAgendamento.AGENDADO)).isEqualTo("badge-blue");
        assertThat(fmt.statusClasse(StatusAgendamento.CONCLUIDO)).isEqualTo("badge-green");
        assertThat(fmt.statusClasse(StatusAgendamento.CANCELADO)).isEqualTo("badge-red");
        assertThat(fmt.statusClasse(StatusAgendamento.NAO_COMPARECEU)).isEqualTo("badge-amber");
        assertThat(fmt.statusClasse(null)).isEqualTo("badge-neutral");
    }

    @Test
    void formataMoedaEPercentualDeReceita() {
        assertThat(fmt.moeda(new BigDecimal("125.50"))).contains("125,50");
        assertThat(fmt.moeda(null)).contains("0,00");

        assertThat(fmt.percentualReceita(new BigDecimal("50"), new BigDecimal("200"))).isEqualTo(25);
        assertThat(fmt.percentualReceita(new BigDecimal("300"), new BigDecimal("200"))).isEqualTo(100);
        assertThat(fmt.percentualReceita(null, new BigDecimal("200"))).isZero();
        assertThat(fmt.percentualReceita(new BigDecimal("50"), BigDecimal.ZERO)).isZero();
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
}

package com.plataforma.agendamento.domain.bloqueio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.plataforma.agendamento.domain.Profissional;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/**
 * Testes unitários da entidade {@link BloqueioAgenda}.
 */
class BloqueioAgendaTest {

    private static final LocalDateTime INICIO = LocalDateTime.of(2099, 1, 5, 9, 0);
    private static final LocalDateTime FIM = LocalDateTime.of(2099, 1, 5, 11, 0);

    @Test
    void rejeitaIntervaloInvalido() {
        assertThatThrownBy(() -> new BloqueioAgenda(null, INICIO, INICIO, "Feriado"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BloqueioAgenda(null, FIM, INICIO, "Feriado"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BloqueioAgenda(null, null, FIM, "Feriado"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BloqueioAgenda(null, INICIO, null, "Feriado"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void bloqueioGeralAfetaQualquerProfissionalEmIntervaloSobreposto() {
        BloqueioAgenda geral = new BloqueioAgenda(null, INICIO, FIM, "Feriado Nacional");
        assertThat(geral.isGeral()).isTrue();
        assertThat(geral.getMotivo()).isEqualTo("Feriado Nacional");
        assertThat(geral.bloqueia(1L, INICIO.minusMinutes(30), INICIO.plusMinutes(30))).isTrue();
        assertThat(geral.bloqueia(2L, INICIO, FIM)).isTrue();
        assertThat(geral.bloqueia(1L, INICIO.minusHours(1), INICIO)).isFalse();
        assertThat(geral.bloqueia(1L, FIM, FIM.plusHours(1))).isFalse();
    }

    @Test
    void bloqueioPorProfissionalAfetaApenasOProfissionalEAtualiza() {
        Profissional p1 = mock(Profissional.class);
        when(p1.getId()).thenReturn(1L);
        BloqueioAgenda folga = new BloqueioAgenda(p1, INICIO, FIM, "Folga");

        assertThat(folga.isGeral()).isFalse();
        assertThat(folga.bloqueia(1L, INICIO, INICIO.plusHours(1))).isTrue();
        assertThat(folga.bloqueia(2L, INICIO, INICIO.plusHours(1))).isFalse();

        folga.atualizar(null, FIM, FIM.plusHours(2), "Férias");
        assertThat(folga.isGeral()).isTrue();
        assertThat(folga.getInicio()).isEqualTo(FIM);
        assertThat(folga.getFim()).isEqualTo(FIM.plusHours(2));
        assertThat(folga.getMotivo()).isEqualTo("Férias");
        assertThat(folga.bloqueia(2L, FIM, FIM.plusHours(1))).isTrue();
    }
}

package com.plataforma.agendamento.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.plataforma.agendamento.domain.HorarioAtendimento;
import com.plataforma.agendamento.domain.Profissional;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Testes unitários das regras de {@link HorarioAtendimento}.
 */
class HorarioAtendimentoTest {

    private final Profissional profissional = new Profissional("Ana", "a@ex.com", true, Set.of(1L));

    @Test
    void rejeitaIntervaloInvalido() {
        assertThatThrownBy(() -> new HorarioAtendimento(profissional, DayOfWeek.MONDAY,
                LocalTime.of(10, 0), LocalTime.of(10, 0))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void detectaSobreposicao() {
        HorarioAtendimento h = new HorarioAtendimento(profissional, DayOfWeek.MONDAY,
                LocalTime.of(8, 0), LocalTime.of(12, 0));
        assertThat(h.sobrepoe(DayOfWeek.MONDAY, LocalTime.of(11, 0), LocalTime.of(13, 0))).isTrue();
        assertThat(h.sobrepoe(DayOfWeek.MONDAY, LocalTime.of(12, 0), LocalTime.of(13, 0))).isFalse();
        assertThat(h.sobrepoe(DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(10, 0))).isFalse();
        assertThat(profissional.getServicoIds()).containsExactly(1L);
    }
}

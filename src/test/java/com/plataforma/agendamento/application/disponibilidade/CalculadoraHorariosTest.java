package com.plataforma.agendamento.application.disponibilidade;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Testes unitários do cálculo de slots livres.
 */
class CalculadoraHorariosTest {

    private static final LocalDate DIA = LocalDate.of(2099, 1, 5);
    private static final LocalDateTime ANTES = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final Duration H1 = Duration.ofMinutes(60);
    private static final Duration MEIA = Duration.ofMinutes(30);

    private static LocalDateTime t(int h, int m) {
        return DIA.atTime(h, m);
    }

    private static Intervalo i(int h1, int m1, int h2, int m2) {
        return new Intervalo(t(h1, m1), t(h2, m2));
    }

    @Test
    void geraSlotsAteOFimDaFaixaInclusiveNaBorda() {
        var r = CalculadoraHorarios.calcular(DIA, List.of(i(9, 0, 11, 0)), H1, MEIA, List.of(), ANTES);
        assertThat(r).containsExactly(t(9, 0), t(9, 30), t(10, 0));
    }

    @Test
    void servicoMaiorQueAFaixaNaoGeraSlots() {
        var r = CalculadoraHorarios.calcular(DIA, List.of(i(9, 0, 9, 30)), H1, MEIA, List.of(), ANTES);
        assertThat(r).isEmpty();
    }

    @Test
    void agendamentoRemoveSlotsSobrepostosMasNaoOsAdjacentes() {
        var r = CalculadoraHorarios.calcular(DIA, List.of(i(9, 0, 13, 0)), H1, MEIA,
                List.of(i(10, 0, 11, 0)), ANTES);
        assertThat(r).containsExactly(t(9, 0), t(11, 0), t(11, 30), t(12, 0));
    }

    @Test
    void sobreposicaoParcialRemoveSlot() {
        var r = CalculadoraHorarios.calcular(DIA, List.of(i(9, 0, 11, 0)), MEIA, MEIA,
                List.of(i(9, 15, 9, 45)), ANTES);
        assertThat(r).containsExactly(t(10, 0), t(10, 30));
    }

    @Test
    void multiplasFaixasEDescartaPassado() {
        var r = CalculadoraHorarios.calcular(DIA, List.of(i(14, 0, 15, 0), i(9, 0, 10, 0)), MEIA, MEIA,
                List.of(), t(9, 30));
        assertThat(r).containsExactly(t(14, 0), t(14, 30));
    }

    @Test
    void faixaDeOutroDiaEIgnorada() {
        var outro = new Intervalo(DIA.plusDays(1).atTime(9, 0), DIA.plusDays(1).atTime(10, 0));
        assertThat(CalculadoraHorarios.calcular(DIA, List.of(outro), MEIA, MEIA, List.of(), ANTES)).isEmpty();
    }
}

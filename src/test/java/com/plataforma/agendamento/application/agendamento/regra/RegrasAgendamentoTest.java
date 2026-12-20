package com.plataforma.agendamento.application.agendamento.regra;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.plataforma.agendamento.application.agendamento.ConflitoAgendamentoException;
import com.plataforma.agendamento.application.agendamento.RegraAgendamentoException;
import com.plataforma.agendamento.domain.HorarioAtendimento;
import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.infrastructure.HorarioAtendimentoRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.bloqueio.BloqueioAgendaRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Testes unitários de cada {@link RegraAgendamento}.
 */
class RegrasAgendamentoTest {

    /** 2099-01-05 é segunda-feira. */
    private static final LocalDateTime SEGUNDA_9H = LocalDateTime.of(2099, 1, 5, 9, 0);
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2099-01-01T00:00:00Z"), ZoneOffset.UTC);

    private final Profissional profissional = mock(Profissional.class);
    private final Servico servico = new Servico("Corte", null, 60, BigDecimal.TEN, true);

    private ContextoAgendamento ctx(LocalDateTime inicio, Long ignorar) {
        return ContextoAgendamento.de(profissional, servico, inicio, ignorar);
    }

    @Test
    void contextoCalculaFimPelaDuracao() {
        assertThatCode(() -> {
            if (!ctx(SEGUNDA_9H, null).fim().equals(SEGUNDA_9H.plusMinutes(60))) {
                throw new IllegalStateException("fim incorreto");
            }
        }).doesNotThrowAnyException();
    }

    @Test
    void naoPassadoRejeitaPassadoEAceitaFuturo() {
        RegraNaoPassado regra = new RegraNaoPassado(RELOGIO);
        assertThatThrownBy(() -> regra.validar(ctx(LocalDateTime.of(2098, 12, 31, 9, 0), null)))
                .isInstanceOf(RegraAgendamentoException.class).hasMessageContaining("passado");
        assertThatThrownBy(() -> regra.validar(ctx(LocalDateTime.of(2099, 1, 1, 0, 0), null)))
                .isInstanceOf(RegraAgendamentoException.class);
        assertThatCode(() -> regra.validar(ctx(SEGUNDA_9H, null))).doesNotThrowAnyException();
    }

    @Test
    void bloqueioFuturoRejeitaAlemDaAntecedenciaMaxima() {
        RegraBloqueioFuturo regra = new RegraBloqueioFuturo(RELOGIO, 30);
        assertThatCode(() -> regra.validar(ctx(LocalDateTime.of(2099, 1, 30, 9, 0), null)))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> regra.validar(ctx(LocalDateTime.of(2099, 3, 1, 9, 0), null)))
                .isInstanceOf(RegraAgendamentoException.class).hasMessageContaining("antecedência");
    }

    @Test
    void servicoAtendidoExigeServicoNoProfissional() {
        Servico persistido = mock(Servico.class);
        when(persistido.getId()).thenReturn(7L);
        when(persistido.getDuracaoMinutos()).thenReturn(30);
        ContextoAgendamento c = ContextoAgendamento.de(profissional, persistido, SEGUNDA_9H, null);
        RegraServicoAtendido regra = new RegraServicoAtendido();

        when(profissional.getServicoIds()).thenReturn(Set.of(1L));
        assertThatThrownBy(() -> regra.validar(c)).isInstanceOf(RegraAgendamentoException.class)
                .hasMessageContaining("não atende");
        when(profissional.getServicoIds()).thenReturn(Set.of(7L));
        assertThatCode(() -> regra.validar(c)).doesNotThrowAnyException();
    }

    @Test
    void horarioAtendimentoValidaJanelaEMesmoDia() {
        HorarioAtendimentoRepository repo = mock(HorarioAtendimentoRepository.class);
        when(profissional.getId()).thenReturn(1L);
        when(repo.findByProfissionalIdOrderByDiaSemanaAscInicioAsc(1L)).thenReturn(List.of(
                new HorarioAtendimento(profissional, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(12, 0))));
        RegraHorarioAtendimento regra = new RegraHorarioAtendimento(repo);

        assertThatCode(() -> regra.validar(ctx(SEGUNDA_9H, null))).doesNotThrowAnyException();
        assertThatThrownBy(() -> regra.validar(ctx(SEGUNDA_9H.withHour(11).withMinute(30), null)))
                .isInstanceOf(RegraAgendamentoException.class).hasMessageContaining("Fora do horário");
        assertThatThrownBy(() -> regra.validar(ctx(SEGUNDA_9H.plusDays(1), null)))
                .isInstanceOf(RegraAgendamentoException.class);
        assertThatThrownBy(() -> regra.validar(ctx(SEGUNDA_9H.withHour(23).withMinute(30), null)))
                .isInstanceOf(RegraAgendamentoException.class);
    }

    @Test
    void conflitoUsaConsultaConformeRemarcacao() {
        AgendamentoRepository repo = mock(AgendamentoRepository.class);
        when(profissional.getId()).thenReturn(1L);
        RegraConflito regra = new RegraConflito(repo);
        LocalDateTime fim = SEGUNDA_9H.plusMinutes(60);

        assertThatCode(() -> regra.validar(ctx(SEGUNDA_9H, null))).doesNotThrowAnyException();
        when(repo.existeSobreposicao(1L, StatusAgendamento.AGENDADO, SEGUNDA_9H, fim)).thenReturn(true);
        assertThatThrownBy(() -> regra.validar(ctx(SEGUNDA_9H, null)))
                .isInstanceOf(ConflitoAgendamentoException.class);

        assertThatCode(() -> regra.validar(ctx(SEGUNDA_9H, 5L))).doesNotThrowAnyException();
        when(repo.existeSobreposicaoExceto(eq(1L), eq(StatusAgendamento.AGENDADO), any(), any(), anyLong()))
                .thenReturn(true);
        assertThatThrownBy(() -> regra.validar(ctx(SEGUNDA_9H, 5L)))
                .isInstanceOf(ConflitoAgendamentoException.class);
    }

    @Test
    void bloqueioAgendaRejeitaQuandoExisteBloqueioSobreposto() {
        BloqueioAgendaRepository repo = mock(BloqueioAgendaRepository.class);
        when(profissional.getId()).thenReturn(1L);
        RegraBloqueioAgenda regra = new RegraBloqueioAgenda(repo);
        LocalDateTime fim = SEGUNDA_9H.plusMinutes(60);

        assertThatCode(() -> regra.validar(ctx(SEGUNDA_9H, null))).doesNotThrowAnyException();
        when(repo.existeBloqueio(1L, SEGUNDA_9H, fim)).thenReturn(true);
        assertThatThrownBy(() -> regra.validar(ctx(SEGUNDA_9H, null)))
                .isInstanceOf(ConflitoAgendamentoException.class)
                .hasMessageContaining("bloqueio");
        assertThatThrownBy(() -> regra.validar(ctx(SEGUNDA_9H, 5L)))
                .isInstanceOf(ConflitoAgendamentoException.class);
    }
}

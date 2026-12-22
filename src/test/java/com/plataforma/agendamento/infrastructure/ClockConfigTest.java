package com.plataforma.agendamento.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import java.time.Clock;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/**
 * O relógio deve seguir o fuso do estabelecimento, não o do servidor.
 */
class ClockConfigTest {

    private Clock relogio(String fuso) {
        EstabelecimentoService service = mock(EstabelecimentoService.class);
        when(service.obter()).thenReturn(new Estabelecimento("Agenda", fuso));
        return new ClockConfig().clock(service);
    }

    @Test
    void usaFusoDoEstabelecimento() {
        Clock clock = relogio("America/Sao_Paulo");
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("America/Sao_Paulo"));
        assertThat(clock.withZone(ZoneId.of("UTC")).getZone()).isEqualTo(ZoneId.of("UTC"));
        assertThat(clock.instant()).isNotNull();
    }

    @Test
    void fusoInvalidoCaiNoDoSistema() {
        assertThat(relogio("Nao/Existe").getZone()).isEqualTo(ZoneId.systemDefault());
    }
}

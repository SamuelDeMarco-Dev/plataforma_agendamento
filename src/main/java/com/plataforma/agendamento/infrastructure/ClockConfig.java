package com.plataforma.agendamento.infrastructure;

import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.function.Supplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fornece o relógio do sistema, substituível em testes.
 */
@Configuration
public class ClockConfig {

    /**
     * Relógio no fuso horário configurado do estabelecimento (e não no fuso do servidor, geralmente UTC).
     *
     * @param estabelecimentos configurações do estabelecimento
     * @return relógio
     */
    @Bean
    public Clock clock(EstabelecimentoService estabelecimentos) {
        return new RelogioEstabelecimento(() -> fuso(estabelecimentos));
    }

    private static ZoneId fuso(EstabelecimentoService estabelecimentos) {
        try {
            return ZoneId.of(estabelecimentos.obter().getFusoHorario());
        } catch (RuntimeException ex) {
            return ZoneId.systemDefault();
        }
    }

    /**
     * Relógio cujo fuso é resolvido a cada leitura, acompanhando a configuração do estabelecimento.
     */
    static final class RelogioEstabelecimento extends Clock {

        private final Supplier<ZoneId> fuso;

        RelogioEstabelecimento(Supplier<ZoneId> fuso) {
            this.fuso = fuso;
        }

        @Override
        public ZoneId getZone() {
            return fuso.get();
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.system(zone);
        }

        @Override
        public Instant instant() {
            return Instant.now();
        }
    }
}

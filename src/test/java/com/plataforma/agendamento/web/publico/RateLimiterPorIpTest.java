package com.plataforma.agendamento.web.publico;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/**
 * Testes unitários de {@link RateLimiterPorIp}.
 */
class RateLimiterPorIpTest {

    @Test
    void permiteAteOLimiteEBloqueiaExcedenteComRetryAfter() {
        RelogioMutavel clock = new RelogioMutavel(Instant.parse("2099-01-05T12:00:00Z"));
        RateLimiterPorIp limiter = new RateLimiterPorIp(clock, 3, 60);

        assertThat(limiter.tentarConsumir("203.0.113.1")).isZero();
        clock.avancar(Duration.ofSeconds(10));
        assertThat(limiter.tentarConsumir("203.0.113.1")).isZero();
        clock.avancar(Duration.ofSeconds(10));
        assertThat(limiter.tentarConsumir("203.0.113.1")).isZero();
        clock.avancar(Duration.ofSeconds(5));

        assertThat(limiter.tentarConsumir("203.0.113.1")).isEqualTo(35L);
        assertThat(limiter.tentarConsumir("203.0.113.2")).isZero();

        clock.avancar(Duration.ofSeconds(35));
        assertThat(limiter.tentarConsumir("203.0.113.1")).isZero();
    }

    @Test
    void trataIpNuloOuEmBrancoELimparResetaContagem() {
        RelogioMutavel clock = new RelogioMutavel(Instant.parse("2099-01-05T12:00:00Z"));
        RateLimiterPorIp limiter = new RateLimiterPorIp(clock, 1, 30);

        assertThat(limiter.tentarConsumir(null)).isZero();
        assertThat(limiter.tentarConsumir("   ")).isEqualTo(30L);

        limiter.limpar();
        assertThat(limiter.tentarConsumir("")).isZero();
    }

    @Test
    void limpaChavesExpiradasQuandoExcedeLimiteInterno() {
        RelogioMutavel clock = new RelogioMutavel(Instant.parse("2099-01-05T12:00:00Z"));
        RateLimiterPorIp limiter = new RateLimiterPorIp(clock, 1, 10);

        for (int i = 0; i < 1025; i++) {
            assertThat(limiter.tentarConsumir("10.0." + (i / 256) + "." + (i % 256))).isZero();
        }
        clock.avancar(Duration.ofSeconds(15));
        assertThat(limiter.tentarConsumir("10.0.0.0")).isZero();
    }

    @Test
    void rejeitaParametrosInvalidos() {
        Clock clock = Clock.fixed(Instant.parse("2099-01-05T12:00:00Z"), ZoneOffset.UTC);

        assertThatThrownBy(() -> new RateLimiterPorIp(clock, 0, 60))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RateLimiterPorIp(clock, 5, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static final class RelogioMutavel extends Clock {

        private Instant atual;

        private RelogioMutavel(Instant inicial) {
            this.atual = inicial;
        }

        private void avancar(Duration duracao) {
            this.atual = this.atual.plus(duracao);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return atual;
        }
    }
}

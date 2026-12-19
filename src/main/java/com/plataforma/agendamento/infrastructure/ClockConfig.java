package com.plataforma.agendamento.infrastructure;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fornece o relógio do sistema, substituível em testes.
 */
@Configuration
public class ClockConfig {

    /**
     * Relógio padrão no fuso do sistema.
     *
     * @return relógio
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}

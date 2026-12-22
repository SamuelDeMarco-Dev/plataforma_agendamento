package com.plataforma.agendamento.web.publico;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registra interceptors da API e páginas públicas de agendamento e autoatendimento.
 */
@Configuration
public class WebPublicoConfig implements WebMvcConfigurer {

    private final RateLimitPublicoInterceptor rateLimitInterceptor;
    private final RateLimitAutoatendimentoInterceptor rateLimitAutoatendimentoInterceptor;

    /**
     * Cria a configuração.
     *
     * @param rateLimitInterceptor interceptor de rate limit por IP para mutações públicas (POST)
     * @param rateLimitAutoatendimentoInterceptor interceptor de rate limit por IP para consultas por token (GET)
     */
    public WebPublicoConfig(RateLimitPublicoInterceptor rateLimitInterceptor,
            RateLimitAutoatendimentoInterceptor rateLimitAutoatendimentoInterceptor) {
        this.rateLimitInterceptor = rateLimitInterceptor;
        this.rateLimitAutoatendimentoInterceptor = rateLimitAutoatendimentoInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/api/publico/agendamentos", "/api/publico/agendamentos/**");
        registry.addInterceptor(rateLimitAutoatendimentoInterceptor)
                .addPathPatterns("/agendamento/**", "/api/publico/agendamentos/**");
    }
}

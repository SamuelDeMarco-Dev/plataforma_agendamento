package com.plataforma.agendamento.web.publico;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registra interceptors da API pública de agendamento.
 */
@Configuration
public class WebPublicoConfig implements WebMvcConfigurer {

    private final RateLimitPublicoInterceptor rateLimitInterceptor;

    /**
     * Cria a configuração.
     *
     * @param rateLimitInterceptor interceptor de rate limit por IP
     */
    public WebPublicoConfig(RateLimitPublicoInterceptor rateLimitInterceptor) {
        this.rateLimitInterceptor = rateLimitInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/api/publico/agendamentos");
    }
}

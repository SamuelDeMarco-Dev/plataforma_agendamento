package com.plataforma.agendamento.web.publico;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Interceptor que aplica rate limit por IP nas tentativas de criação de agendamento público.
 */
@Component
public class RateLimitPublicoInterceptor implements HandlerInterceptor {

    private final RateLimiterPorIp rateLimiter;

    /**
     * Cria o interceptor.
     *
     * @param rateLimiter limitador por IP
     */
    public RateLimitPublicoInterceptor(RateLimiterPorIp rateLimiter) {
        this.rateLimiter = rateLimiter;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (HttpMethod.POST.matches(request.getMethod())) {
            long retryAfter = rateLimiter.tentarConsumir(request.getRemoteAddr());
            if (retryAfter > 0) {
                throw new LimiteRequisicoesExcedidoException(retryAfter);
            }
        }
        return true;
    }
}

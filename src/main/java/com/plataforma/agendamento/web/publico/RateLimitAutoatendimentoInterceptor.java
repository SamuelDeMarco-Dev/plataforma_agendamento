package com.plataforma.agendamento.web.publico;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Interceptor que aplica rate limit por IP nas consultas públicas por token de autoatendimento
 * ({@code GET /agendamento/{token}} e {@code GET /api/publico/agendamentos/{token}/**}),
 * mitigando enumeração de tokens sem restringir o fluxo normal de navegação do cliente.
 */
@Component
public class RateLimitAutoatendimentoInterceptor implements HandlerInterceptor {

    private final RateLimiterPorIp rateLimiter;

    /**
     * Cria o interceptor com configuração própria para leituras de autoatendimento.
     *
     * @param clock relógio do sistema
     * @param maxRequisicoes máximo de consultas por IP na janela (padrão 30)
     * @param janelaSegundos duração da janela em segundos (padrão 60)
     */
    public RateLimitAutoatendimentoInterceptor(Clock clock,
            @Value("${app.agendamento.autoatendimento.rate-limit.max-requisicoes:30}") int maxRequisicoes,
            @Value("${app.agendamento.autoatendimento.rate-limit.janela-segundos:60}") long janelaSegundos) {
        this.rateLimiter = new RateLimiterPorIp(clock, maxRequisicoes, janelaSegundos);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (HttpMethod.GET.matches(request.getMethod())) {
            long retryAfter = rateLimiter.tentarConsumir(request.getRemoteAddr());
            if (retryAfter > 0) {
                throw new LimiteRequisicoesExcedidoException(retryAfter);
            }
        }
        return true;
    }

    /**
     * Limpa os registros acumulados (útil em testes).
     */
    public void limpar() {
        rateLimiter.limpar();
    }
}

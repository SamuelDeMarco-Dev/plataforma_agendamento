package com.plataforma.agendamento.web.publico;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Limitador simples de requisições por IP com janela deslizante em memória.
 */
@Component
public class RateLimiterPorIp {

    private static final int LIMITE_CHAVES_PARA_LIMPEZA = 1024;

    private final Clock clock;
    private final int maxRequisicoes;
    private final Duration janela;
    private final ConcurrentMap<String, Deque<Instant>> registros = new ConcurrentHashMap<>();

    /**
     * Cria o limitador com configuração das propriedades da aplicação.
     *
     * @param clock relógio usado para medir a janela
     * @param maxRequisicoes máximo de requisições por IP na janela (padrão 10)
     * @param janelaSegundos duração da janela em segundos (padrão 60)
     */
    @Autowired
    public RateLimiterPorIp(Clock clock,
            @Value("${app.agendamento.publico.rate-limit.max-requisicoes:10}") int maxRequisicoes,
            @Value("${app.agendamento.publico.rate-limit.janela-segundos:60}") long janelaSegundos) {
        if (maxRequisicoes <= 0) {
            throw new IllegalArgumentException("maxRequisicoes deve ser positivo");
        }
        if (janelaSegundos <= 0) {
            throw new IllegalArgumentException("janelaSegundos deve ser positiva");
        }
        this.clock = clock;
        this.maxRequisicoes = maxRequisicoes;
        this.janela = Duration.ofSeconds(janelaSegundos);
    }

    /**
     * Tenta registrar uma nova requisição para o IP informado.
     *
     * @param ip endereço IP do solicitante
     * @return {@code 0} se permitida, ou o tempo mínimo em segundos para nova tentativa se bloqueada
     */
    public long tentarConsumir(String ip) {
        String chave = (ip == null || ip.isBlank()) ? "desconhecido" : ip.trim();
        Instant agora = clock.instant();
        Instant limite = agora.minus(janela);
        long[] esperaSegundos = {0L};

        registros.compute(chave, (k, fila) -> {
            Deque<Instant> atual = fila != null ? fila : new ArrayDeque<>();
            descartarExpirados(atual, limite);
            if (atual.size() >= maxRequisicoes) {
                Instant maisAntigo = atual.peekFirst();
                long restanteMs = Duration.between(agora, maisAntigo.plus(janela)).toMillis();
                esperaSegundos[0] = Math.max(1L, (restanteMs + 999L) / 1000L);
            } else {
                atual.addLast(agora);
            }
            return atual;
        });

        if (registros.size() > LIMITE_CHAVES_PARA_LIMPEZA) {
            limparExpirados(limite);
        }
        return esperaSegundos[0];
    }

    /**
     * Remove todos os registros acumulados (útil em testes).
     */
    public void limpar() {
        registros.clear();
    }

    private void limparExpirados(Instant limite) {
        for (String chave : registros.keySet()) {
            registros.computeIfPresent(chave, (k, fila) -> {
                descartarExpirados(fila, limite);
                return fila.isEmpty() ? null : fila;
            });
        }
    }

    private static void descartarExpirados(Deque<Instant> fila, Instant limite) {
        while (!fila.isEmpty() && !fila.peekFirst().isAfter(limite)) {
            fila.pollFirst();
        }
    }
}

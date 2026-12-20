package com.plataforma.agendamento.web.publico;

/**
 * Sinaliza que o limite de requisições por IP foi excedido (HTTP 429).
 */
public class LimiteRequisicoesExcedidoException extends RuntimeException {

    private final long retryAfterSegundos;

    /**
     * Cria a exceção com o tempo mínimo de espera antes de nova tentativa.
     *
     * @param retryAfterSegundos segundos até a liberação de uma nova requisição
     */
    public LimiteRequisicoesExcedidoException(long retryAfterSegundos) {
        super("Muitas tentativas de agendamento. Tente novamente em alguns instantes.");
        this.retryAfterSegundos = retryAfterSegundos;
    }

    /**
     * Retorna o tempo mínimo de espera em segundos para o cabeçalho {@code Retry-After}.
     *
     * @return segundos de espera
     */
    public long getRetryAfterSegundos() {
        return retryAfterSegundos;
    }
}

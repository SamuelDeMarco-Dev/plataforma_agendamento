package com.plataforma.agendamento.web;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Corpo padronizado de erro da API.
 *
 * @param timestamp momento do erro
 * @param status código HTTP
 * @param erro descrição curta do status
 * @param mensagem mensagem detalhada
 * @param campos erros de validação por campo (vazio se não houver)
 */
public record ErroResponse(OffsetDateTime timestamp, int status, String erro, String mensagem,
        Map<String, String> campos) {
}

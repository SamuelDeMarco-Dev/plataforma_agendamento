package com.plataforma.agendamento.web.publico;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

/**
 * Dados de entrada para criação pública de agendamento por nome e WhatsApp.
 *
 * @param nome nome completo da cliente
 * @param whatsapp número de WhatsApp no formato E.164 BR (ex.: {@code +5511999990000})
 * @param servicoId identificador do serviço desejado
 * @param profissionalId identificador do profissional desejado
 * @param inicio data e hora de início do agendamento
 */
public record AgendamentoPublicoRequest(
        @NotBlank @Size(max = 120) String nome,
        @Schema(example = "+5511999990000", description = "WhatsApp no formato E.164 brasileiro")
        @NotBlank
        @Pattern(regexp = REGEX_WHATSAPP_E164_BR,
                message = "WhatsApp deve estar no formato E.164 BR (ex.: +5511999990000)")
        String whatsapp,
        @NotNull Long servicoId,
        @NotNull Long profissionalId,
        @NotNull LocalDateTime inicio) {

    /**
     * Expressão regular para número brasileiro no formato E.164 ({@code +55}, DDD válido sem zero,
     * celular com 9 dígitos iniciando por 9 ou fixo com 8 dígitos iniciando por 2 a 5).
     */
    public static final String REGEX_WHATSAPP_E164_BR = "^\\+55[1-9]{2}(?:9\\d{8}|[2-5]\\d{7})$";
}

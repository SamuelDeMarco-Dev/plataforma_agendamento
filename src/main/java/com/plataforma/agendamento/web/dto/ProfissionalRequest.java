package com.plataforma.agendamento.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Set;

/**
 * Dados de entrada para criar ou atualizar um profissional.
 *
 * @param nome nome do profissional
 * @param email e-mail único
 * @param ativo se está ativo (padrão {@code true})
 * @param servicoIds identificadores dos serviços atendidos
 */
public record ProfissionalRequest(
        @NotBlank @Size(max = 120) String nome,
        @NotBlank @Email @Size(max = 160) String email,
        Boolean ativo,
        Set<Long> servicoIds) {
}

package com.plataforma.agendamento.web.cliente;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Dados de entrada para criar ou atualizar um cliente.
 *
 * @param nome nome completo
 * @param email e-mail opcional (válido e único quando informado)
 * @param telefone telefone com 8 a 20 caracteres (dígitos, espaço, +, -, parênteses)
 */
public record ClienteRequest(
        @NotBlank @Size(max = 120) String nome,
        @Email @Size(max = 160) String email,
        @NotBlank @Pattern(regexp = "[0-9+()\\- ]{8,20}") String telefone) {
}

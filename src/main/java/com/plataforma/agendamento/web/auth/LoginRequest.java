package com.plataforma.agendamento.web.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Credenciais de login (também usadas no registro de clientes).
 *
 * @param email e-mail
 * @param senha senha
 */
public record LoginRequest(@NotBlank @Email String email, @NotBlank String senha) {
}

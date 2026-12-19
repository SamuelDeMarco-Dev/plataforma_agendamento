package com.plataforma.agendamento.web.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Dados de registro de um usuário {@code CLIENTE}.
 *
 * @param email e-mail (login)
 * @param senha senha (8 a 72 caracteres)
 */
public record RegistroRequest(@NotBlank @Email @Size(max = 160) String email,
        @NotBlank @Size(min = 8, max = 72) String senha) {
}

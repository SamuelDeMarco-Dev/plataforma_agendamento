package com.plataforma.agendamento.web.auth;

import com.plataforma.agendamento.application.auth.AuthService;
import com.plataforma.agendamento.domain.usuario.Papel;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Registro e login: endpoints públicos que retornam um JWT.
 */
@RestController
@Tag(name = "Autenticação", description = "Registro e login (públicos)")
@SecurityRequirements
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService service;

    /**
     * Cria o controller.
     *
     * @param service serviço de autenticação
     */
    public AuthController(AuthService service) {
        this.service = service;
    }

    /**
     * Registra um usuário {@code CLIENTE} e já retorna seu token.
     *
     * @param req dados de registro
     * @return token (201)
     */
    @Operation(summary = "Registra um usuário CLIENTE e retorna o token")
    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse registrar(@Valid @RequestBody RegistroRequest req) {
        return TokenResponse.de(service.emitir(service.registrar(req.email(), req.senha(), Papel.CLIENTE)));
    }

    /**
     * Autentica e retorna um token; credenciais inválidas → 401.
     *
     * @param req credenciais
     * @return token
     */
    @Operation(summary = "Autentica e retorna o token JWT")
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest req) {
        return TokenResponse.de(service.login(req.email(), req.senha()));
    }
}

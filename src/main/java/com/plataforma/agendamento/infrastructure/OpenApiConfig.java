package com.plataforma.agendamento.infrastructure;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Configuração do OpenAPI (springdoc): metadados da API e esquema {@code bearerAuth} (JWT)
 * aplicado globalmente. Swagger UI em {@code /swagger-ui.html}; especificação em {@code /v3/api-docs}.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Plataforma de Agendamento API", version = "v1",
                description = "API REST de serviços, profissionais, clientes e agendamentos."),
        security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
@SecurityScheme(name = OpenApiConfig.BEARER_AUTH, type = SecuritySchemeType.HTTP,
        scheme = "bearer", bearerFormat = "JWT",
        description = "Token obtido em POST /api/auth/login ou /api/auth/registro")
public class OpenApiConfig {

    /** Nome do esquema de segurança JWT no OpenAPI. */
    public static final String BEARER_AUTH = "bearerAuth";
}

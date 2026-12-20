package com.plataforma.agendamento.infrastructure;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

/**
 * Configuração do OpenAPI (springdoc): metadados da API. A autenticação é por sessão após o login
 * com Google ({@code /oauth2/authorization/google}); no Swagger UI basta estar logado no mesmo
 * navegador. Swagger UI em {@code /swagger-ui.html}; especificação em {@code /v3/api-docs}.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Plataforma de Agendamento API", version = "v1",
                description = "API REST de serviços, profissionais, clientes e agendamentos. "
                        + "Rotas administrativas exigem login Google (sessão) de um e-mail em ADMIN_EMAILS."))
public class OpenApiConfig {
}

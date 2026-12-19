# Plataforma de Agendamento

Aplicação web para agendamento de serviços, construída com Spring Boot. O projeto está na fase de fundação: estrutura, banco de dados, qualidade, CI e padrões de contribuição.

> Funcionalidades, testes e arquitetura detalhada: [docs/FUNCIONALIDADES.md](docs/FUNCIONALIDADES.md).

## Stack

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 3.5 (Web, Thymeleaf, Validation, Actuator, Data JPA) |
| Banco de dados | PostgreSQL 16 (via Docker Compose) |
| Migrations | Flyway |
| Testes | JUnit 5 / Spring Boot Test, H2 em memória (modo PostgreSQL) |
| Qualidade | Checkstyle, JaCoCo (cobertura mínima 80% de linhas), Javadoc |
| Build | Maven Wrapper (`./mvnw`) |
| CI | GitHub Actions (`./mvnw verify` em cada PR e push na `main`) |

## Pré-requisitos

- JDK 21
- Docker e Docker Compose (para o banco local)

## Como rodar

```bash
# 1. Suba o PostgreSQL
docker compose up -d
# opcional: outra porta no host
# POSTGRES_PORT=5433 docker compose up -d

# 2. Rode a aplicação (perfil padrão: dev)
./mvnw spring-boot:run
```

A aplicação sobe em `http://localhost:8080` e o health check fica em `http://localhost:8080/actuator/health`. O Flyway aplica as migrations de `src/main/resources/db/migration` na inicialização.

Variáveis de conexão (perfil `dev`), com seus valores padrão:

| Variável | Padrão |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/agendamento` |
| `DB_USERNAME` | `agendamento` |
| `DB_PASSWORD` | `agendamento` |

Para parar o banco: `docker compose down` (adicione `-v` para apagar os dados).

## Documentação da API (Swagger) e autenticação

Com a aplicação rodando, o Swagger UI fica em `http://localhost:8080/swagger-ui.html` e a especificação OpenAPI em `http://localhost:8080/v3/api-docs` (ambos públicos, sem token).

Os endpoints `/api/**` (exceto `/api/auth/**`) exigem JWT:

1. Obtenha um token em `POST /api/auth/registro` (cria usuário `CLIENTE`) ou `POST /api/auth/login`:
   ```bash
   curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
     -d '{"email":"admin@exemplo.com","senha":"senha-forte"}'
   ```
   A resposta traz `{token, tipo, expiraEmSegundos, papel}`.
2. No Swagger UI, clique em **Authorize** (esquema `bearerAuth`), cole apenas o valor de `token` e confirme; as chamadas seguintes enviam `Authorization: Bearer <token>`.

**Primeiro ADMIN:** o registro público cria apenas `CLIENTE`. Para ter um administrador, defina `ADMIN_EMAIL` e `ADMIN_SENHA` antes de subir a aplicação (`AdminInicial`): se ambos estiverem definidos e o e-mail ainda não existir, o usuário `ADMIN` é criado na inicialização.

```bash
ADMIN_EMAIL=admin@exemplo.com ADMIN_SENHA=senha-forte ./mvnw spring-boot:run
```

## Testes e verificação

```bash
./mvnw verify
```

Executa build, testes (H2, sem Docker), Checkstyle, Javadoc e a checagem de cobertura do JaCoCo. Relatório de cobertura em `target/site/jacoco/index.html`.

## Contribuição

Veja `CONTRIBUTING.md`. Cada mudança é uma issue com branch e PR próprios, e commits no formato `tipo task#N: descrição`. Todo PR deve atualizar `docs/FUNCIONALIDADES.md` quando alterar funcionalidades, testes ou arquitetura.

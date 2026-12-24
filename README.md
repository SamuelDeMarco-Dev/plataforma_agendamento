# Plataforma de Agendamento

Aplicação web para agendamento de serviços, construída com Spring Boot. O projeto está na fase de fundação: estrutura, banco de dados, qualidade, CI e padrões de contribuição.

> Funcionalidades, testes e arquitetura detalhada: [docs/FUNCIONALIDADES.md](docs/FUNCIONALIDADES.md) · Painel administrativo (capturas): [docs/UI_ADMIN.md](docs/UI_ADMIN.md).

## Stack

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 3.5 (Web, Thymeleaf, Validation, Actuator, Data JPA) |
| Banco de dados | PostgreSQL 16 (via Docker Compose) |
| Migrations | Flyway |
| Testes | JUnit 5 / Spring Boot Test, H2 em memória (modo PostgreSQL), Testcontainers (PostgreSQL 16, integração `*IT`), Playwright for Java (E2E em Chromium headless) |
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

A aplicação sobe em `http://localhost:8080`, o link público de agendamento fica em `http://localhost:8080/agendar` (mobile-first, sem login) e o health check fica em `http://localhost:8080/actuator/health`. O Flyway aplica as migrations de `src/main/resources/db/migration` na inicialização.

Variáveis de conexão (perfil `dev`), com seus valores padrão:

| Variável | Padrão |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/agendamento` |
| `DB_USERNAME` | `agendamento` |
| `DB_PASSWORD` | `agendamento` |

Para parar o banco: `docker compose down` (adicione `-v` para apagar os dados).

## Documentação da API (Swagger) e autenticação

Com a aplicação rodando, o Swagger UI fica em `http://localhost:8080/swagger-ui.html` e a especificação OpenAPI em `http://localhost:8080/v3/api-docs` (ambos públicos, sem token).

O login é feito com **Google SSO** (OAuth2/OIDC, sessão). Rotas `/api/**` exigem papel `ADMIN`; `/api/publico/**`, `/agendar/**`, `/agendamento/**`, Swagger e `/actuator/health` são abertos. Sem login, `/api/**` responde 401; logado sem ser admin, 403.

**Variáveis de ambiente** (nunca commite valores reais):

| Variável | Descrição |
|---|---|
| `GOOGLE_CLIENT_ID` | ID do cliente OAuth criado no Google Cloud |
| `GOOGLE_CLIENT_SECRET` | Segredo do cliente OAuth |
| `WHATSAPP_TOKEN` / `WHATSAPP_PHONE_ID` | Opcionais. Ativam o envio automático pela WhatsApp Cloud API da Meta (ver [Notificações por WhatsApp](docs/FUNCIONALIDADES.md)). Sem eles, só os links `wa.me` gratuitos ficam ativos |
| `APP_PUBLIC_URL` | Opcional. URL pública base (ex.: `https://agenda.chimbadev.tech`) usada para compor o link `/agendamento/{token}` nas mensagens de WhatsApp |
| `ADMIN_EMAILS` | E-mails adicionais (separados por vírgula) com papel `ADMIN`. Sem nenhum admin cadastrado, o primeiro login Google vira o dono; depois ele gerencia administradores em `/admin/configuracoes` |

**Como criar as credenciais no Google Cloud:**

1. Acesse o [Google Cloud Console](https://console.cloud.google.com/) e crie (ou selecione) um projeto.
2. Em **APIs e serviços → Tela de permissão OAuth**, configure o app (tipo *Externo*, ou *Interno* em Workspace), adicione os escopos `openid`, `profile` e `email` e, em modo de teste, cadastre os e-mails de teste.
3. Em **APIs e serviços → Credenciais → Criar credenciais → ID do cliente OAuth**, escolha *Aplicativo da Web*.
4. Em **URIs de redirecionamento autorizados**, adicione `http://localhost:8080/login/oauth2/code/google` (e a URL de produção equivalente).
5. Copie o ID e o segredo para `GOOGLE_CLIENT_ID` e `GOOGLE_CLIENT_SECRET`.

```bash
GOOGLE_CLIENT_ID=... GOOGLE_CLIENT_SECRET=... ADMIN_EMAILS=voce@exemplo.com ./mvnw spring-boot:run
```

Acesse `http://localhost:8080/login` (ou `/oauth2/authorization/google`) para entrar; após autenticar com um e-mail em `ADMIN_EMAILS`, o painel administrativo abre em `http://localhost:8080/admin` e o Swagger UI compartilha a mesma sessão. Logout: botão **Sair** no painel ou `POST /logout`.

### Entrar como admin localmente (somente perfil `dev`)

**Login do cliente (opcional):** em `/agendar` o botão "Entrar com Google" (mesmo client OAuth, sem novos segredos) preenche nome e WhatsApp nos próximos agendamentos; `/meus-agendamentos` lista próximos e anteriores (com cancelar/remarcar pelo autoatendimento), permite editar o perfil e sair. O login de cliente recebe apenas o papel `CLIENTE`: nunca acessa `/admin` e não cria administrador nem dono (o primeiro login vira dono só pelo `/login` do painel). `/agendar` continua funcionando sem login. **Vínculo seguro (sem verificação por WhatsApp):** o WhatsApp digitado **nunca** vincula a conta a um cadastro existente. A conta Google só assume um cliente que já tenha o **mesmo e-mail verificado** do Google; caso contrário recebe um cadastro próprio (criado no primeiro agendamento logado ou ao salvar o perfil). Ao agendar logado, o agendamento vai para o perfil da conta (nome e WhatsApp do perfil), sem reaproveitar dados de outro cliente. Agendamentos feitos antes, sem login, só aparecem em `/meus-agendamentos` com prova de posse: abra o link de autoatendimento `/agendamento/{token}` já logado e clique em **Adicionar à minha conta** (com a opção de levar também os demais agendamentos do mesmo cliente). A conta precisa ter o perfil (nome e WhatsApp) preenchido antes; agendamentos já vinculados a outra conta não podem ser movidos.

Sem credenciais do Google, o perfil `dev` (padrão) habilita um login local em `http://localhost:8080/login`: usuário `admin` e senha `admin` por padrão, configuráveis com `DEV_ADMIN_USER` e `DEV_ADMIN_PASSWORD`. Esse login **não existe** em outros perfis (ex.: `prod`). O botão "Entrar com Google" só aparece quando `GOOGLE_CLIENT_ID` está configurado; caso contrário a tela exibe um aviso.

## Docker (aplicação + PostgreSQL)

O `Dockerfile` usa build multi-stage (build Maven + JRE 21) e executa como usuário não root. O `docker-compose.prod.yml` sobe a aplicação e o PostgreSQL com healthcheck.

```bash
# build local e subida (configure as credenciais Google)
GOOGLE_CLIENT_ID=... GOOGLE_CLIENT_SECRET=... ADMIN_EMAILS=voce@exemplo.com \
  docker compose -f docker-compose.prod.yml up --build -d
```

A aplicação fica em `http://localhost:8080` (`/actuator/health`). Para usar a imagem publicada no GHCR em vez de build local:

```bash
APP_IMAGE=ghcr.io/samueldemarco-dev/plataforma_agendamento:latest \
GOOGLE_CLIENT_ID=... GOOGLE_CLIENT_SECRET=... ADMIN_EMAILS=voce@exemplo.com \
  docker compose -f docker-compose.prod.yml up -d
```

Variáveis principais: `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `ADMIN_EMAILS`, `APP_IMAGE`, `APP_PORT` (padrão `8080`), `POSTGRES_DB/USER/PASSWORD`. A publicação da imagem no GHCR é feita pelo workflow `.github/workflows/docker-image.yml` (push na `main`/tags `v*`).

## Deploy (VPS)

Deploy em produção (https://agenda.chimbadev.tech) via workflow `Deploy VPS` (com novas tentativas e timeouts explícitos): automático em tags `v*` ou manual em Actions. O workflow `Monitoramento` verifica `/actuator/health` a cada 15 minutos e gerencia issues com a label `incidente`. Passo a passo, secrets, rollback, monitoramento e operação em [docs/DEPLOY.md](docs/DEPLOY.md).

## Segurança

- **Cabeçalhos HTTP:** a `SecurityConfig` aplica CSP (`default-src 'self'`, `frame-ancestors 'none'`, `form-action` permitindo o Google), `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin` e HSTS (`max-age=31536000; includeSubDomains`).
- **CORS:** não há configuração de CORS permissiva; a API é consumida na mesma origem (Swagger/UI no mesmo host). Se um frontend em outra origem for adotado, configurar origens explícitas e métodos/headers mínimos.
- **Segredos:** credenciais (Google OAuth, banco) vêm de variáveis de ambiente; `.env` é ignorado pelo Git. Não commitar valores reais.
- **Dependências/CI:** Dependabot (`.github/dependabot.yml`) monitora Maven e GitHub Actions; CodeQL (`.github/workflows/codeql.yml`) analisa o código Java em PRs/push na `main` e semanalmente.

## Testes e verificação

```bash
./mvnw verify
```

Executa build, testes unitários, de integração (H2, sem Docker), de integração `*IT` com Testcontainers (PostgreSQL 16 real, Failsafe, perfil `it`, exige Docker) e ponta a ponta (E2E com **Playwright for Java** em Chromium headless), além de Checkstyle, Javadoc e a checagem de cobertura do JaCoCo. Relatório de cobertura em `target/site/jacoco/index.html`.

Na primeira execução local (ou no CI), o Chromium do Playwright é necessário. Você pode pré-instalar apenas o Chromium com:

```bash
./mvnw test-compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java \
  -Dexec.mainClass=com.microsoft.playwright.CLI \
  -Dexec.classpathScope=test \
  -Dexec.args="install chromium"
```

Se ainda não estiver instalado localmente, a classe base `BaseE2ETest` instala o Chromium automaticamente sob demanda. Para rodar apenas os testes E2E:

```bash
./mvnw test -Dtest="*E2ETest"
```

### Testes de mutação (PIT)

```bash
./mvnw -Pmutation verify
```

Perfil `mutation` (fora do build padrão por ser lento, ~5 min): roda o PIT sobre `com.plataforma.agendamento.*` (exceto a classe de bootstrap) e falha se o score de mutação ficar abaixo de 60% (`pitest.mutation.threshold`). O JaCoCo é desativado nesse perfil por conflitar com o agente do PIT. Relatório em `target/pit-reports/index.html`. No CI, o job `mutation` roda o mesmo comando e publica o relatório.

**Score atual:** 89% (461 de 518 mutações mortas; 90% de test strength; 99% de cobertura de linhas nas classes mutadas).

## Contribuição

Veja `CONTRIBUTING.md`. Cada mudança é uma issue com branch e PR próprios, e commits no formato `tipo task#N: descrição`. Todo PR deve atualizar `docs/FUNCIONALIDADES.md` quando alterar funcionalidades, testes ou arquitetura.

# Funcionalidades, testes e arquitetura

Documento vivo: **todo PR (MR) que alterar funcionalidades, testes ou arquitetura deve atualizá-lo**, incluindo uma linha no [histórico](#histórico-de-alterações).

## Funcionalidades

### Disponíveis

| Funcionalidade | Descrição | Origem |
|---|---|---|
| Aplicação Spring Boot | Esqueleto web com Thymeleaf, Bean Validation e Actuator | #1 |
| Health check | `GET /actuator/health` | #1 |
| Banco de dados | PostgreSQL 16 via Docker Compose, com healthcheck e volume persistente | #2 |
| Migrations | Flyway; `V1__init.sql` cria `app_info` (valida o pipeline) | #2 |
| Containerização da aplicação | `Dockerfile` multi-stage (build Maven + JRE 21 slim, usuário não root) e `docker-compose.prod.yml` (app + PostgreSQL) com healthcheck; imagem publicada no GHCR pelo workflow `docker-image.yml` | #39 |
| Cadastro de clientes | API REST `/api/clientes`: `GET` (lista por nome), `GET /{id}`, `POST` (201), `PUT /{id}`, `DELETE /{id}` (204); nome, e-mail opcional (único quando informado e normalizado em minúsculas; duplicado → 409) e telefone; validação → 400 com `campos` por campo; inexistente → 404 | #15, #32 |
| CRUD de serviços | `GET/POST /api/servicos`, `GET/PUT/DELETE /api/servicos/{id}`; Bean Validation e erros padronizados (`ErroResponse`) | #13 |
| Profissionais | CRUD REST em `/api/profissionais` (nome, e-mail único, ativo, `servicoIds` atendidos); 404/409 em inexistente/e-mail duplicado; serviço inexistente → 400 | #14 |
| Agendamentos | API REST admin `/api/agendamentos`: `GET` (paginado em `PaginaResponse`, com filtros opcionais `data`, `dataInicio`, `dataFim`, `profissionalId`, `status`, `pagina`, `tamanho`), `GET /resumo-dia` (`data` padrão hoje, `profissionalId` opcional: totais por status + `receitaPrevista` e `receitaRealizada`), `GET /{id}`, `POST` (201), `PATCH /{id}/cancelar`, `PATCH /{id}/concluir`, `PATCH /{id}/nao-compareceu`, `PATCH /{id}/remarcar` (`{inicio}`); fim calculado pela duração do serviço; status `AGENDADO`/`CANCELADO`/`CONCLUIDO`/`NAO_COMPARECEU`. Regras: dentro do horário de atendimento do profissional, profissional atende o serviço, não no passado, referências existentes/ativas (violação → 422); sobreposição com agendamento ativo do profissional → 409. Transições: só `AGENDADO` pode ser cancelado, concluído, marcado como não compareceu ou remarcado (senão 409); remarcação recalcula o fim e revalida passado, horário de atendimento e conflito ignorando o próprio agendamento | #16, #17, #30 |
| Tratamento de erros | `@RestControllerAdvice` global (`ApiExceptionHandler`): toda falha responde `ErroResponse {timestamp, status, erro, mensagem, campos}` — 400 validação/JSON/parâmetros inválidos, 404, 409, 422, 429 (com `Retry-After`) e `ResponseStatusException` | #16, #30, #32 |
| Login Google SSO (substitui o JWT de #18) | Spring Security OAuth2 Login (OIDC, sessão) com Google; credenciais em `GOOGLE_CLIENT_ID`/`GOOGLE_CLIENT_SECRET`. Apenas e-mails verificados listados em `ADMIN_EMAILS` viram `ADMIN` (demais `CLIENTE`); o usuário é criado/atualizado em `usuario` a cada login (`AuthService.sincronizar`). `/api/**` exige `ADMIN`; `/api/publico/**`, `/agendar/**`, Swagger e health são abertos. Sem login em `/api/**` → 401, sem papel → 403 (`ErroResponse`). Removidos `/api/auth/registro`, `/api/auth/login`, `AdminInicial` e senhas | #28 (antes #18) |
| Dono do estabelecimento e configurações | Após o login Google o usuário cai direto em `/admin`. Bootstrap: se não existe nenhum `ADMIN`, o primeiro login vira o **dono** (`usuario.dono`); `ADMIN_EMAILS` segue valendo como lista adicional (fixa, não removível pelo painel). Quem já é ADMIN no banco mantém o papel. Em `/admin/configuracoes` o admin adiciona/remove administradores por e-mail (não é possível remover o dono, a si mesmo ou e-mails de `ADMIN_EMAILS`) e edita nome, descrição, endereço, WhatsApp, logo (URL), cor de destaque (`#rrggbb`, opcional) e fuso horário (tabela `estabelecimento`, registro único), aplicados no topo e nos tokens visuais de `/agendar`. Acesso negado mostra o e-mail usado. Migrations V11 e V12 | #72, #83 |
| Documentação OpenAPI/Swagger | springdoc-openapi: Swagger UI em `/swagger-ui.html` e especificação em `/v3/api-docs`, públicos (`permitAll`); chamadas autenticadas pela sessão do login Google; endpoints agrupados por tags | #19, #28 |
| Horários de atendimento | `GET/POST /api/profissionais/{id}/horarios` e `DELETE .../horarios/{horarioId}` (dia da semana, início, fim); rejeita fim ≤ início (400) e sobreposição no mesmo dia (409) | #14 |
| Horários disponíveis | `GET /api/publico/horarios?servico=&profissional=&data=` (aberto, sem autenticação): slots livres do dia a partir das faixas de atendimento, duração do serviço (o slot deve terminar dentro da faixa), agendamentos `AGENDADO` e bloqueios (gerais ou do profissional); inícios em passos de `app.agendamento.passo-minutos` (padrão 30) a partir do início da faixa, só no futuro. `profissional` opcional: agrega todos os ativos que atendem o serviço (resposta ordenada por início, com `profissionalId`/`profissionalNome`). 404 serviço/profissional inexistente, 422 inativo ou que não atende, 400 sem `servico`/`data`. Cálculo puro em `CalculadoraHorarios` | #31 |
| Segurança (cabeçalhos e dependências) | `SecurityConfig` envia CSP, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy` e HSTS; sem CORS permissivo (API mesma origem). Dependabot monitora Maven/Actions e CodeQL analisa Java em PR/push/agenda; segredos apenas por variáveis de ambiente | #38 |
| Domínio com herança e polimorfismo | `Pessoa` abstrata (`@MappedSuperclass`: nome, e-mail, telefone/WhatsApp) com `Cliente` e `Profissional`; regras de agendamento como `RegraAgendamento` (não passado, bloqueio futuro, serviço atendido, horário de atendimento, conflito, bloqueio de agenda) aplicadas em cadeia pelo `AgendamentoService`. API inalterada | #27, #29 |
| Bloqueios de agenda | Entidade `BloqueioAgenda` (`profissional` opcional = bloqueio geral, `inicio`, `fim`, `motivo`) para folgas, feriados e férias; API admin `/api/bloqueios` (`GET`, `GET /{id}`, `POST` 201, `PUT /{id}`, `DELETE /{id}` 204); validação de intervalo (`fim <= inicio` → 400) e profissional inexistente (400); `RegraBloqueioAgenda` recusa agendamentos e remarcações sobrepostos com 409 | #29 |
| Agendamento público | `POST /api/publico/agendamentos` (aberto, sem autenticação; 201): recebe `nome`, `whatsapp` (E.164 BR validado: `^\+55[1-9]{2}(?:9\d{8}\|[2-5]\d{7})$`), `servicoId`, `profissionalId` e `inicio`; reaproveita toda a cadeia de `RegraAgendamento` (422/409) e, após validação, reutiliza o `Cliente` existente pelo WhatsApp (sem sobrescrever dados/e-mail) ou cria um novo sem e-mail (`V10`). Rate limit simples por IP em janela deslizante (`RateLimiterPorIp` + `RateLimitPublicoInterceptor`), configurável em `app.agendamento.publico.rate-limit.max-requisicoes` (padrão 10) e `janela-segundos` (padrão 60), retornando 429 + `Retry-After` | #32 |
| UI admin (Thymeleaf) | Painel administrativo responsivo em `/admin/**` (protegido por `ROLE_ADMIN`, com `/login` Google SSO e `/acesso-negado` 403) sobre o design system (`tokens.css`, `base.css` e `admin.css`, sem framework): navegação lateral no desktop e barra inferior fixa no mobile, marca/logo do estabelecimento, dashboard (resumo do dia, receita realizada/prevista, operação, agendamentos do dia com ações rápidas, próximos 14 dias e bloqueios), CRUD de serviços/valores (`/admin/servicos`), profissionais e horários (`/admin/profissionais` e `/admin/profissionais/{id}/horarios`), bloqueios (`/admin/bloqueios`), configurações (`/admin/configuracoes`), gestão de agendamentos com filtros, paginação, cadastro rápido de cliente, remarcação e transições de status (`/admin/agendamentos`) e estados vazios ilustrados. Capturas em [docs/UI_ADMIN.md](UI_ADMIN.md) e [docs/DESIGN.md](DESIGN.md) | #33, #84 |
| Notificações por WhatsApp | Abstração `NotificadorWhatsApp` com dois provedores. **(1) Padrão, gratuito:** links `https://wa.me/<número>?text=...` com mensagem pré-preenchida; em `/admin/agendamentos` cada agendamento ativo tem os botões *Confirmar no WhatsApp* e *Lembrar no WhatsApp* (o dono envia com um toque), e a tela de confirmação de `/agendar` tem o botão para o cliente avisar o estabelecimento. **(2) Opcional, desligado por padrão:** WhatsApp Cloud API da Meta (`NotificadorCloudApi`), criada só se `WHATSAPP_TOKEN` e `WHATSAPP_PHONE_ID` estiverem configurados; envia a confirmação logo após criar o agendamento e um lembrete 24h antes (job `@Scheduled`, a cada 15 min, `app.whatsapp.intervalo-lembrete-ms`). Os envios ficam registrados em `notificacao_whatsapp` (única por agendamento + tipo, V13), sem reenvio duplicado; falhas do provedor não derrubam o agendamento e são tentadas de novo no próximo ciclo. Textos editáveis em `/admin/configuracoes` (`msg_confirmacao`, `msg_lembrete`) com as variáveis `{cliente}`, `{servico}`, `{profissional}`, `{data}`, `{hora}` e `{estabelecimento}`; em branco usa o texto padrão. **Custos e limites da Cloud API:** a Meta cobra por conversa/mensagem conforme categoria e país (há janelas e cotas gratuitas que mudam com o tempo — consulte a tabela de preços vigente da Meta), exige conta WhatsApp Business verificada, e texto livre só é entregue dentro da janela de 24h após o cliente escrever; fora dela é obrigatório usar modelos de mensagem aprovados, que este projeto ainda não envia. Por isso o envio automático não deve ser tratado como gratuito nem garantido; o provedor `wa.me` é o caminho sem custo. Migration V13 | #90 |
| UI pública de agendamento | Página Thymeleaf mobile-first `GET /agendar` (aberta, sem login, construída sobre o design system `tokens.css` + `base.css` + `agendar.css`, desacoplada de `admin.css`, e JS vanilla `agendar.js`): cabeçalho com logo, nome, endereço e WhatsApp do estabelecimento, suporte à cor de destaque personalizada (`estabelecimento.cor_destaque`), etapas minimalistas, cards de serviço ativo com preço e duração, profissional opcional (sem expor e-mail/telefone), seleção de dia em carrossel de 14 dias + seletor de data, grade de horários livres via `GET /api/publico/horarios`, formulário com nome e WhatsApp (máscara BR normalizada para E.164 BR) e confirmação via `POST /api/publico/agendamentos` com resumo, link de autoatendimento `/agendamento/{token}` (com botão copiar/abrir) e botão para WhatsApp; suporta pré-seleção por query (`?servico=&profissional=&data=`). Capturas em [docs/DESIGN.md](DESIGN.md) | #34, #83, #91 |
| Autoatendimento do cliente (cancelar/remarcar) | Cada agendamento recebe um `token_publico` criptográfico não adivinhável (192 bits em Base64 URL-safe, migration V14). Página aberta `GET /agendamento/{token}` e API `/api/publico/agendamentos/{token}` (`GET`, `GET /horarios`, `GET /horarios/proximo`, `POST /cancelar`, `POST /remarcar`) mostram o resumo público (sem expor e-mails) e permitem cancelar ou remarcar reaproveitando horários disponíveis (ignorando o próprio intervalo do agendamento) e toda a cadeia de `RegraAgendamento`, respeitando `antecedencia_minima_horas` configurável em `/admin/configuracoes` (padrão 2h; 0 desativa). Link `/agendamento/{token}` exibido na confirmação de `/agendar` e incluído nas mensagens de WhatsApp via variável `{link}` (com base opcional `APP_PUBLIC_URL` / `app.url-publica`). Rate limit por IP para consultas (GET, padrão 30/60s) e mutações (POST, padrão 10/60s), retornando 429 + `Retry-After` | #91 |
| Deploy resiliente e monitoramento | Workflow `Deploy VPS` (`.github/workflows/deploy.yml`) com timeout explícito (job, etapas, SSH e `curl`) e novas tentativas com espera progressiva em `ssh-keyscan`, `ssh` e `scp`; workflow agendado `Monitoramento` (`.github/workflows/monitoramento.yml`, a cada 15 min) verifica `https://agenda.chimbadev.tech/actuator/health` e abre/atualiza issue com label `incidente` ao falhar, fechando-a ao normalizar. Detalhes em [docs/DEPLOY.md](DEPLOY.md) | #89 |
| Aviso ao dono de novo agendamento e relatórios | **(1) Novos agendamentos no painel:** contador/badge na navegação administrativa (`AdminModelAdvice` + `NovosAgendamentosService`) e card *Novos desde a última visita* em `/admin` com botão *Marcar como vistos* (`POST /admin/novos/marcar-vistos`), rastreado via cookie `HttpOnly` (`admin_ultimo_agendamento_id`) sem nova migration; quando o provedor WhatsApp Cloud API (#90) estiver ativo e o estabelecimento tiver WhatsApp configurado, `NotificacaoWhatsAppAgendador`/`NotificacaoWhatsAppService` envia aviso automático ao WhatsApp do estabelecimento (`TipoNotificacao.AVISO_DONO`, registrado em `notificacao_whatsapp` sem duplicidade). **(2) Relatórios (`/admin/relatorios`):** `RelatorioService` e `AdminRelatorioController` exibem faturamento realizado, previsto e a realizar (total e evolução diária), ticket médio, serviços mais procurados, taxas de faltas e cancelamentos e clientes recorrentes (2+ agendamentos), com atalhos/filtros de período, filtro opcional por profissional e exportação CSV UTF-8 (`GET /admin/relatorios/exportar.csv`) com proteção contra injeção de fórmulas | #92 |
| Visão de agenda (calendário dia/semana) | Página `/admin/agenda` (`AdminAgendaController`, `templates/admin/agenda.html`, `static/js/agenda.js` em JS vanilla) alimentada por `GET /api/admin/agenda?inicio=&fim=&profissional=` (`AdminAgendaApiController`, `AgendaService`, máx. 31 dias). **Dia:** uma coluna por profissional, linhas de 30 min na faixa do expediente (padrão 07:00–20:00, ampliada conforme expediente/agendamentos). **Semana:** 7 colunas (seg–dom) com filtro por profissional. Hoje/anterior/próximo/seletor de data e linha da hora atual. Cards posicionados pelo início, altura proporcional à duração e simultâneos lado a lado, com cor por status via tokens + ícone + rótulo, legenda e filtro de cancelados. Bloqueios e horários fora do expediente aparecem hachurados. Clique no card abre modal com WhatsApp, concluir, faltou, cancelar e remarcar (`origem=agenda` volta à agenda); clique em horário vazio abre `/admin/agendamentos` com data, hora e profissional preenchidos. No celular: um profissional por vez, em abas. Link *Agenda* é a primeira opção do menu após a Visão Geral | #98 |

### Planejadas

Nenhuma pendência aberta no milestone **M7 - Engajamento** (#90, #91 e #92 concluídas).

## Testes

| Teste | Tipo | O que valida |
|---|---|---|
| `AgendamentoApplicationTests.contextLoads` | Integração (`@SpringBootTest`, perfil `test`) | Contexto Spring sobe, Flyway aplica as migrations no H2 e o Hibernate valida o schema |
| `ClienteControllerTest` | Integração (`@SpringBootTest` + MockMvc, perfil `test`) | CRUD de `/api/clientes`, normalização de e-mail, e-mail opcional (múltiplos nulos), conflito de e-mail (409), validação (400) e 404 |
| `ServicoServiceTest` | Unitário (Mockito) | Criação, atualização, busca inexistente (404) e remoção de serviços |
| `ServicoControllerTest` | Integração (`@SpringBootTest` + MockMvc, H2) | Ciclo CRUD completo, validação 400 com erros por campo, JSON inválido e 404 |
| `ProfissionalControllerTest` | Integração (`@SpringBootTest` + MockMvc, H2) | CRUD de profissionais, validação, e-mail duplicado, horários (criação, ordenação, sobreposição, intervalo inválido, remoção) |
| `HorarioAtendimentoTest` | Unitário | Intervalo inválido e regra de sobreposição |
| `GoogleSsoTest` | Integração (`@SpringBootTest` + MockMvc `oauth2Login()`, H2) | 401 sem login, 403 sem papel `ADMIN`, ADMIN cria serviço, rotas públicas abertas, redirecionamento ao Google, rotas de senha removidas, papel por `ADMIN_EMAILS`, upsert de usuário, e-mail não verificado rejeitado, cabeçalhos de segurança (CSP/HSTS/nosniff/frame/referrer) |
| `OpenApiDocsTest` | Integração (`@SpringBootTest` + MockMvc, H2) | `/v3/api-docs` e Swagger UI respondem 200 sem token; metadados da API presentes |
| `AgendamentoControllerTest` | Integração (`@SpringBootTest` + MockMvc, H2) | Criação com fim calculado, conflito (409), cancelamento libera horário, passado/fora do atendimento/serviço não atendido/referência inexistente (422), validação (400), 404 e formato padronizado de erro; remarcação (sucesso, conflito 409, regras 422); conclusão e não comparecimento com transições inválidas (→ 409); listagem com filtros (dia, período, profissional, status) e paginação; resumo do dia (contagens e receitas); proteção 401/403 nas rotas admin |
| `AgendamentoTest` | Unitário | Transições de status da entidade `Agendamento` (`concluir`, `marcarNaoCompareceu`, estados finais) |

| `PostgresIntegrationIT` | Integração (`@SpringBootTest`, perfil `it`, Testcontainers PostgreSQL 16) | Migrations Flyway (V1..V9) aplicadas no PostgreSQL real e repositórios (serviço, cliente, profissional/horário, agendamento/sobreposição, usuário) persistindo e consultando corretamente |
| `RegrasAgendamentoTest` | Unitário (Mockito) | Cada `RegraAgendamento`: não passado, bloqueio futuro, serviço atendido, horário de atendimento, conflito (criação e remarcação) e bloqueio de agenda |
| `PessoaTest` | Unitário | Polimorfismo de `Pessoa` (`Cliente`/`Profissional`) |
| `BloqueioAgendaTest` | Unitário | Intervalo inválido, bloqueio geral e por profissional, atualização e sobreposição |
| `BloqueioAgendaControllerTest` | Integração (`@SpringBootTest` + MockMvc, H2) | CRUD de `/api/bloqueios` (geral e por profissional), validações (400/404), proteção ADMIN (401/403) e recusa (409) de agendamentos e remarcações dentro de bloqueios |
| `RateLimiterPorIpTest` | Unitário | Janela deslizante por IP, isolamento entre IPs, `Retry-After`, limpeza de chaves expiradas, reset e parâmetros inválidos |
| `AgendamentoPublicoControllerTest` | Integração (`@SpringBootTest` + MockMvc, H2) | `POST /api/publico/agendamentos` sem autenticação, criação/reutilização de cliente por WhatsApp sem e-mail, preservação de e-mail existente, validação E.164 BR (400), reaproveitamento de regras/bloqueios (422/409 sem cliente órfão) e rate limit por IP (429 + `Retry-After`) |
| `NotificacaoWhatsAppServiceTest`, `NotificadorCloudApiTest`, `MensagemWhatsAppTest` | Integração (H2) e unitários | Provedor falso: confirmação, lembrete 24h e aviso ao dono (`AVISO_DONO`) enviados uma única vez, recusa/falha do provedor sem registro, Cloud API simulada com `MockRestServiceServer`, modelos e links `wa.me` |
| `RelatorioServiceTest` | Integração (H2) | Consolidação de faturamento realizado/previsto/diário, ticket médio, serviços mais procurados, taxas de faltas/cancelamentos, clientes recorrentes, filtro por profissional, período vazio/inválido e exportação CSV com escape contra fórmulas |
| `AdminNovosAgendamentosTest` | Integração (`@SpringBootTest` + MockMvc, H2) | Contador/badge na navegação, lista *Novos desde a última visita* em `/admin`, atualização do cookie `HttpOnly`, ação `POST /admin/novos/marcar-vistos`, normalização de cookies inválidos/obsoletos e proteção em `/login` |
| `AdminRelatorioControllerTest` | Integração (`@SpringBootTest` + MockMvc, H2) | Proteção `ADMIN` (redirect `/login` e 403), renderização de `/admin/relatorios` com filtros de período/profissional, tratamento de período invertido e download CSV em `/admin/relatorios/exportar.csv` (200 e 400) |
| `AdminAgendaControllerTest` | Integração (`@SpringBootTest` + MockMvc, H2) | Proteção `ADMIN`, página `/admin/agenda`, JSON de `/api/admin/agenda` (agendamentos, bloqueios, expediente, filtro e validação de intervalo), retorno `origem=agenda` das ações e pré-preenchimento do cadastro rápido |
| `AdminUiControllerTest` | Integração (`@SpringBootTest` + MockMvc, H2) | Segurança de `/admin/**` (redirect `/login`, 403 `/acesso-negado`, `ROLE_ADMIN`), dashboard em widgets, CRUD MVC de serviços, profissionais/horários, bloqueios e gestão de agendamentos (filtros, criação, cliente rápido, remarcação e transições) |
| `AdminFormatadorTest` | Unitário | Formatação de dias da semana, rótulos/classes de status, moeda BRL, percentual de receita e extração do nome do usuário autenticado |
| `AgendamentoPublicoViewControllerTest` | Integração (`@SpringBootTest` + MockMvc, H2) e unitário | `GET /agendar` sem login, filtragem de serviços/profissionais ativos sem expor e-mails, pré-carregamento de horários por query (com e sem profissional), tratamento amigável de parâmetros inválidos, estado vazio, assets `/css/admin.css`, `/css/agendar.css` e `/js/agendar.js`, fluxo público completo até `POST /api/publico/agendamentos` e formatação de duração/preço/dias |
| `AgendamentoPublicoE2ETest` | E2E (`@SpringBootTest(RANDOM_PORT)` + Playwright for Java, Chromium headless, H2) | Fluxo completo da UI pública mobile-first (`/agendar`): seleção de serviço, filtro dinâmico de profissionais, escolha de dia/horário via API pública, máscara/validação de WhatsApp, confirmação na tela, persistência de agendamento e cliente sem e-mail, remoção do slot ocupado e tratamento de conflito em tempo real (409) |
| `AutoatendimentoControllerTest` | Integração (`@SpringBootTest` + MockMvc, H2) | Geração de tokens públicos únicos, `GET /agendamento/{token}` (200 sem expor e-mails / 404), API `/api/publico/agendamentos/{token}` (resumo, horários livres ignorando próprio intervalo, `/proximo`, cancelamento, remarcação com conflitos/bloqueios/regras), antecedência mínima configurável (`0`, `1h`, `2h+`, já iniciado) e rate limit por IP (GET e POST → 429 + `Retry-After`) |
| `AutoatendimentoE2ETest` | E2E (`@SpringBootTest(RANDOM_PORT)` + Playwright for Java, Chromium headless, H2) | Fluxo completo do cliente: agenda em `/agendar`, recebe e abre `/agendamento/{token}`, remarca horário, cancela com atualização em tempo real, bloqueio dentro da antecedência mínima e 404 para token inválido |
| `AdminE2ETest` | E2E (`@SpringBootTest(RANDOM_PORT)` + Playwright for Java, Chromium headless, H2) | Login Google SSO mockado (`MockGoogleSsoTestConfig` passando por `SecurityConfig.mapear` e `AuthService.sincronizar`), redirecionamento `/admin` → `/login`, rejeição de e-mail não verificado (`/login?error`), 403 `/acesso-negado` e logout CSRF para `CLIENTE`, login `ADMIN` + CRUDs de serviços, profissionais/horários, bloqueios, cliente rápido, agendamentos/transições e cancelamento de agendamento originado na UI pública |

- Testes MockMvc existentes rodam autenticados com `@WithMockUser(roles = "ADMIN")`; testes E2E em navegador real (`BaseE2ETest` + `MockGoogleSsoTestConfig`) interceptam `/oauth2/authorization/google` para um endpoint exclusivo de teste que autentica uma sessão OIDC real com `SecurityConfig.mapear`; o perfil `test` define credenciais Google fictícias e `app.admin.emails` só para testes.
- Perfil `test` usa H2 em memória (`MODE=PostgreSQL`): os testes unitários/controller/E2E não exigem Docker.
- Perfil `it` usa Testcontainers (`postgres:16-alpine`, `@ServiceConnection`): os testes `*IT` rodam no PostgreSQL 16 real (Failsafe, no `verify`) e exigem Docker.
- Comando: `./mvnw verify` (testes unitários, integração e E2E Playwright + Checkstyle + Javadoc + JaCoCo).
- Cobertura mínima: 80% de linhas (`jacoco.minimum.coverage`); abaixo disso o build falha.
- CI: `.github/workflows/ci.yml` instala o Chromium do Playwright (com cache em `~/.cache/ms-playwright`), roda `./mvnw -B -ntp verify` (incluindo os testes E2E) em PRs e push na `main` e publica o relatório JaCoCo como artefato. `.github/workflows/codeql.yml` roda análise CodeQL (Java) e `.github/dependabot.yml` monitora atualizações de Maven/GitHub Actions.

## Arquitetura

### Pacotes

Base: `com.plataforma.agendamento`. Organização em camadas:

| Pacote | Responsabilidade |
|---|---|
| `web` | Controllers MVC/REST e views Thymeleaf; adaptação HTTP ↔ aplicação |
| `application` | Casos de uso e orquestração; transações |
| `domain` | Entidades e regras de negócio, sem dependência de framework web |
| `infrastructure` | Persistência (JPA), integrações e configurações técnicas |

### Modelo de domínio (herança e regras)

```mermaid
classDiagram
    class Pessoa {
        <<abstract>>
        Long id
        String nome
        String email
        String telefone
        getPapelDescricao() String
    }
    Pessoa <|-- Cliente
    Pessoa <|-- Profissional
    class Profissional {
        boolean ativo
        Set~Long~ servicoIds
    }
    class RegraAgendamento {
        <<interface>>
        validar(ContextoAgendamento)
    }
    RegraAgendamento <|.. RegraNaoPassado
    RegraAgendamento <|.. RegraBloqueioFuturo
    RegraAgendamento <|.. RegraServicoAtendido
    RegraAgendamento <|.. RegraHorarioAtendimento
    RegraAgendamento <|.. RegraConflito
    RegraAgendamento <|.. RegraBloqueioAgenda
    AgendamentoService --> "1..*" RegraAgendamento : aplica em cadeia
    Agendamento --> Cliente
    Agendamento --> Profissional
    Agendamento --> Servico
    Profissional "1" --> "*" HorarioAtendimento
    BloqueioAgenda --> "0..1" Profissional
```

Regras em `application.agendamento.regra`, ordenadas por `@Order`. `app.agendamento.antecedencia-maxima-dias` (padrão 36500) limita a antecedência máxima.

Dependências fluem `web → application → domain`; `infrastructure` implementa as portas exigidas pelo domínio/aplicação.

### Configuração e perfis

| Perfil | Arquivo | Banco |
|---|---|---|
| `dev` (padrão) | `application-dev.properties` | PostgreSQL local (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) |
| `test` | `src/test/resources/application-test.properties` | H2 em memória |
| `it` | `src/test/resources/application-it.properties` | PostgreSQL 16 real via Testcontainers (`@ServiceConnection`, executado pelo Failsafe) |

Comuns (`application.properties`): `ddl-auto=validate` (o schema é responsabilidade exclusiva do Flyway), `open-in-view=false`, migrations em `classpath:db/migration`.

Segurança: `spring.security.oauth2.client.registration.google.*` (`GOOGLE_CLIENT_ID`/`GOOGLE_CLIENT_SECRET`, nunca commitar valores reais) e `app.admin.emails` (`ADMIN_EMAILS`, separados por vírgula). Configuração em `infrastructure.security.SecurityConfig`; 401/403 em `/api/**` são encaminhados ao `ApiExceptionHandler`, enquanto `/admin/**` redireciona sem login para `/login` e encaminha 403 para `/acesso-negado`. CSRF desligado apenas em `/api/**`.

### Banco de dados

| Migration | Conteúdo |
|---|---|
| `V1__init.sql` | Tabela `app_info (id, versao, criado_em)` com registro da versão `0.0.1` |
| `V2__servicos.sql` | Tabela `servico (id, nome, descricao, duracao_minutos, preco, ativo)` |
| `V3__profissionais_horarios.sql` | `profissional`, `profissional_servico (profissional_id, servico_id → servico)` e `horario_atendimento` (check `inicio < fim`) |
| `V4__cria_cliente.sql` | Tabela `cliente (id, nome, email, telefone)` com `email` único (`uk_cliente_email`) |
| `V5__agendamentos.sql` | Tabela `agendamento (cliente_id, profissional_id, servico_id, inicio, fim, status)` com check `inicio < fim` e índice `(profissional_id, inicio)` |
| `V6__usuarios.sql` | Tabela `usuario (id, email, senha_hash, papel)` com `email` único e check `papel IN ('ADMIN','CLIENTE')`; senha em BCrypt |
| `V7__pessoa_telefone_profissional.sql` | Coluna opcional `telefone` em `profissional` (atributo comum de `Pessoa`) |
| `V8__usuario_google_sso.sql` | Remove `usuario.senha_hash` e adiciona `usuario.nome` (login Google, #28) |
| `V9__bloqueios_agenda.sql` | Tabela `bloqueio_agenda (id, profissional_id nullable, inicio, fim, motivo)` com check `inicio < fim` e índices para folgas, feriados e férias (#29) |
| `V10__cliente_email_opcional.sql` | Torna `cliente.email` opcional (`DROP NOT NULL`) e adiciona índice `idx_cliente_telefone` em `cliente (telefone)` para busca por WhatsApp (#32) |
| `V11__dono_estabelecimento.sql` | Adiciona `usuario.dono` e cria tabela `estabelecimento` com dados de exibição e fuso horário (#72) |
| `V12__estabelecimento_cor_destaque.sql` | Adiciona coluna opcional `cor_destaque VARCHAR(7)` em `estabelecimento` para personalização da cor de destaque em `/agendar` (#83) |
| `V13__notificacoes_whatsapp.sql` | Adiciona `msg_confirmacao`/`msg_lembrete` em `estabelecimento` e cria `notificacao_whatsapp` (agendamento + tipo únicos) para evitar reenvio duplicado (#90) |
| `V14__autoatendimento_cliente.sql` | Adiciona `token_publico VARCHAR(64) NOT NULL UNIQUE` em `agendamento` e `antecedencia_minima_horas INTEGER NOT NULL DEFAULT 2` em `estabelecimento` (#91) |

Novas migrations seguem `V<n>__<descricao>.sql`; nunca altere uma migration já aplicada.

### Qualidade

- Checkstyle (`config/checkstyle/checkstyle.xml`) na fase `validate`.
- JaCoCo: `prepare-agent`, `report` e `check` (80%) na fase `verify`.
- Javadoc gerado na fase `verify`.

## Histórico de alterações

| Issue | Alteração |
|---|---|
| #1 | Projeto Spring Boot 3.5 / Java 21 com Maven Wrapper e pacotes em camadas |
| #2 | Docker Compose (PostgreSQL 16), Flyway, perfis `dev`/`test` |
| #3 | Checkstyle, JaCoCo 80%, Javadoc |
| #4 | CI no GitHub Actions |
| #5 | Padrão de contribuição (CONTRIBUTING, template de PR, AGENTS/CLAUDE.md) |
| #6 | README geral e este documento |
| #15 | Cadastro de clientes: entidade `Cliente`, migration V4 e API REST `/api/clientes` |
| #13 | CRUD de serviços (`/api/servicos`), migration V2, tratamento de erros padronizado |
| #14 | Profissionais e horários de atendimento (V3, `/api/profissionais`) |
| #16 | Agendamentos com validação de conflito (V5, `/api/agendamentos`) e tratamento de erros global unificado |
| #17 | Cancelamento com transição de status válida e remarcação (`PATCH /api/agendamentos/{id}/remarcar`) com revalidação de conflito; sem nova migration |
| #18 | Autenticação JWT com Spring Security (V6 `usuario`, `/api/auth/registro` e `/api/auth/login`, papéis `ADMIN`/`CLIENTE`, 401/403 padronizados) |
| #19 | Documentação OpenAPI/Swagger (springdoc), esquema `bearerAuth` JWT, `/swagger-ui/**` e `/v3/api-docs/**` públicos; sem nova migration |
| #27 | `Pessoa` abstrata (Cliente/Profissional), regras de agendamento em cadeia (`RegraAgendamento`), migration V7 e diagrama de classes |
| #28 | Login Google SSO (OAuth2 Login) substitui o JWT; V8 remove `usuario.senha_hash` e adiciona `nome` (V7 reservada a outra issue) |
| #29 | Bloqueios de agenda (`BloqueioAgenda`, migration V9, CRUD `/api/bloqueios` e regra `RegraBloqueioAgenda` recusando agendamentos e remarcações com 409) |
| #30 | Gestão de agendamentos pelo admin: listagem filtrada (dia/período, profissional, status) e paginada (`PaginaResponse`), transições `CONCLUIDO` (`PATCH /{id}/concluir`) e `NAO_COMPARECEU` (`PATCH /{id}/nao-compareceu`), e resumo do dia (`GET /api/agendamentos/resumo-dia`); sem nova migration (`status` já é `VARCHAR(20)` sem check) |
| #31 | Horários disponíveis (`GET /api/publico/horarios`, `DisponibilidadeService`/`CalculadoraHorarios`); sem nova migration |
| #39 | Dockerfile multi-stage (Maven + JRE 21, usuário não root), `docker-compose.prod.yml` (app + PostgreSQL, healthcheck) e workflow de publicação da imagem no GHCR |
| #38 | Cabeçalhos de segurança (CSP/HSTS/nosniff/frame/referrer), revisão CORS/segredos, Dependabot e CodeQL; teste de cabeçalhos |
| #32 | Agendamento público (`POST /api/publico/agendamentos`) por nome e WhatsApp E.164 BR com criação/reutilização de `Cliente`, migration V10 (`cliente.email` opcional + índice em `telefone`), reaproveitamento das regras de agendamento e rate limit por IP (429 + `Retry-After`) |
| #33 | Painel administrativo em Thymeleaf estilo widgets Apple (`/admin/**`, `/login`, `/acesso-negado`, CSS próprio `admin.css`), CRUDs de serviços, profissionais/horários, bloqueios e gestão de agendamentos, testes MVC (`AdminUiControllerTest`, `AdminFormatadorTest`) e documentação com capturas (`docs/UI_ADMIN.md`); sem nova migration |
| #34 | UI pública mobile-first em Thymeleaf (`GET /agendar`, estilo widgets Apple reutilizando `admin.css` + `agendar.css`) integrada a `GET /api/publico/horarios` e `POST /api/publico/agendamentos`, com escolha de serviço, profissional opcional, dia/horário, nome e WhatsApp, tela de confirmação e testes MVC; sem nova migration |
| #36 | Testes E2E com Playwright for Java em Chromium headless cobrindo o fluxo público (`/agendar`), o login Google SSO mockado (`MockGoogleSsoTestConfig`), o controle de acesso (`/login`, `/acesso-negado`, logout) e os fluxos administrativos (`/admin/**`), integrados ao CI com cache do navegador e documentação atualizada; sem nova migration |
| #35 | Testes de integração com Testcontainers + PostgreSQL 16 (perfil `it`, `*IT` executados pelo Failsafe no `verify`) cobrindo migrations Flyway (V1..V10) e repositórios; sem nova migration |
| #90 | Notificações por WhatsApp: links `wa.me` gratuitos (painel e confirmação pública), Cloud API opcional com confirmação + lembrete 24h, registro de envios (V13) e textos editáveis |
| #84 | Novo visual do painel admin aplicado sobre o design system (`tokens.css`, `base.css` e `admin.css` reescrito sem CSS antigo): navegação lateral no desktop e inferior fixa no mobile, tabelas/formulários consistentes, estados vazios ilustrados, marca do estabelecimento no painel/login, testes MVC/E2E e capturas atualizadas em `docs/DESIGN.md` e `docs/UI_ADMIN.md`; sem nova migration |
| #83 | Redesign da página pública `/agendar` com o design system (`tokens.css` + `base.css` + `agendar.css`), cabeçalho com dados do estabelecimento, etapas minimalistas, carrossel de dias, grade de horários, confirmação com resumo e botão para WhatsApp, persistência da cor de destaque em `estabelecimento` (migration `V12`), capturas em `docs/DESIGN.md` e atualização dos testes MVC/IT/E2E |
| #89 | Deploy VPS resiliente (timeouts explícitos e novas tentativas com espera em `ssh-keyscan`/`ssh`/`scp`), workflow de monitoramento agendado a cada 15 min (`.github/workflows/monitoramento.yml`) com gestão automática de issues `incidente`, atualização de `docs/DEPLOY.md`/`README.md` e resolução de marcadores de conflito + atualização de `Planejadas` (M7) em `docs/FUNCIONALIDADES.md`; sem nova migration |
| #91 | Autoatendimento do cliente por token (`/agendamento/{token}` e `/api/publico/agendamentos/{token}/**`): token público não adivinhável em `agendamento` e `antecedencia_minima_horas` configurável em `estabelecimento` (migration V14), remarcação reaproveitando disponibilidade e regras, cancelamento respeitando antecedência mínima, link na confirmação de `/agendar` e nas mensagens de WhatsApp (`{link}` com `APP_PUBLIC_URL` opcional), rate limit por IP (GET/POST) e testes MVC/IT/E2E |
| #92 | Badge/contador de novos agendamentos no painel, lista *Novos desde a última visita* com cookie `HttpOnly` e botão *Marcar como vistos*, aviso automático ao WhatsApp do estabelecimento quando a Cloud API (#90) estiver ativa (`TipoNotificacao.AVISO_DONO`) e página `/admin/relatorios` com faturamento realizado/previsto, serviços mais procurados, taxas de faltas/cancelamentos, clientes recorrentes, filtros por período e exportação CSV (`/admin/relatorios/exportar.csv`); sem nova migration |
| #98 | Visão de agenda (calendário dia/semana) em `/admin/agenda` com API JSON `/api/admin/agenda`, modal de ações e cadastro rápido por horário vazio; E2E em `AgendaE2ETest`; sem nova migration |
| #104 | Login do cliente com Google em `/agendar` (opcional, mesmo client OAuth do painel): botão "Entrar com Google" no topo e no passo de confirmação, dados pré-preenchidos após o primeiro agendamento (WhatsApp pedido uma única vez), vínculo ao `Cliente` existente pelo WhatsApp/e-mail sem duplicar (`ClienteContaService`), `cliente.google_subject` (migration `V15`), área `/meus-agendamentos` (próximos/anteriores com link para o autoatendimento por token, perfil nome/WhatsApp e sair). Papel `CLIENTE` separado de `ADMIN`: o login iniciado em `/cliente/entrar` só recebe `ROLE_CLIENTE`, nunca grava em `usuario` e não dispara o bootstrap do dono (#72), que fica exclusivo do login do painel (`/login`). Testes `ClienteLoginTest`, `ClienteContaServiceTest` e `ClienteLoginE2ETest` |

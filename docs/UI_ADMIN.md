# Painel Administrativo (UI Thymeleaf)

Interface web responsiva construída com **Thymeleaf** e **CSS próprio** (`src/main/resources/static/css/admin.css`), sem frameworks CSS pesados, inspirada em **widgets Apple** (grade Bento de cards, tipografia de sistema, barra superior translúcida e numerais tabulares).

## Rotas e segurança

| Rota | Acesso | Função |
|---|---|---|
| `GET /login` | Público | Tela de entrada com botão **Entrar com Google** (`/oauth2/authorization/google`) |
| `GET /acesso-negado` | Público | Página 403 exibida quando um usuário autenticado não possui papel `ADMIN` |
| `GET /admin` | `ADMIN` | Dashboard em cards estilo widgets Apple (resumo do dia, receita, operação, agendamentos do dia, próximos 14 dias e bloqueios) |
| `GET/POST /admin/agendamentos` | `ADMIN` | Gestão de agendamentos: filtros, paginação, novo agendamento, cadastro rápido de cliente, concluir, faltou, cancelar e remarcar |
| `GET/POST /admin/servicos` | `ADMIN` | CRUD de serviços, duração, valores e disponibilidade |
| `GET/POST /admin/profissionais` | `ADMIN` | CRUD de profissionais e associação de serviços atendidos |
| `GET/POST /admin/profissionais/{id}/horarios` | `ADMIN` | Gestão das faixas semanais de horário de atendimento do profissional |
| `GET/POST /admin/bloqueios` | `ADMIN` | CRUD de bloqueios de agenda (gerais ou por profissional) |

Todos os formulários administrativos utilizam proteção CSRF habilitada automaticamente pelo Thymeleaf (`th:action`). Acessos sem autenticação a `/admin/**` redirecionam para `/login`; usuários autenticados sem papel `ADMIN` recebem status HTTP `403` com a tela `/acesso-negado`.

## Capturas de tela

### Login Google SSO (`/login`)

![Tela de login do painel administrativo](imagens/admin-login.png)

### Dashboard em widgets Apple (`/admin`)

![Dashboard administrativo em cards estilo widgets Apple](imagens/admin-dashboard.png)

### Layout responsivo mobile (`/admin`)

![Dashboard administrativo em tela mobile](imagens/admin-dashboard-mobile.png)

### Gestão de agendamentos (`/admin/agendamentos`)

![Tela de gestão de agendamentos com filtros, criação e ações](imagens/admin-agendamentos.png)

### CRUD de serviços e valores (`/admin/servicos`)

![Tela de serviços e valores](imagens/admin-servicos.png)

### CRUD de profissionais e horários (`/admin/profissionais`)

![Tela de profissionais e configuração de horários](imagens/admin-profissionais.png)

### CRUD de bloqueios de agenda (`/admin/bloqueios`)

![Tela de bloqueios de agenda](imagens/admin-bloqueios.png)

Veja a auditoria de UX e as pendências de baixa prioridade em [UX_AUDITORIA.md](UX_AUDITORIA.md).

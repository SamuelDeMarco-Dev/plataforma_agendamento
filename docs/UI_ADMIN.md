# Painel Administrativo (UI Thymeleaf)

Interface web responsiva construída com **Thymeleaf** sobre o [Design system](DESIGN.md) (`tokens.css`, `base.css` e `admin.css`), sem frameworks CSS pesados: layout limpo, navegação lateral no desktop e barra inferior fixa no mobile, tabelas e formulários consistentes, numerais tabulares e estados vazios ilustrados de forma simples.

## Rotas e segurança

| Rota | Acesso | Função |
|---|---|---|
| `GET /login` | Público | Tela de entrada com botão **Entrar com Google** (`/oauth2/authorization/google`) |
| `GET /acesso-negado` | Público | Página 403 exibida quando um usuário autenticado não possui papel `ADMIN` |
| `GET /admin` | `ADMIN` | Dashboard com novos agendamentos desde a última visita (badge e botão *Marcar como vistos*), resumo do dia, receita realizada/prevista, operação, agendamentos do dia, próximos 14 dias e bloqueios |
| `POST /admin/novos/marcar-vistos` | `ADMIN` | Atualiza o cookie de última visita do painel e limpa o contador de novos agendamentos |
| `GET/POST /admin/agendamentos` | `ADMIN` | Gestão de agendamentos: filtros, paginação, novo agendamento, cadastro rápido de cliente, concluir, faltou, cancelar e remarcar |
| `GET /admin/agenda` | `ADMIN` | Calendário dia/semana por profissional com cards por status, bloqueios/expediente hachurados, detalhes e ações em modal (`data` opcional) |
| `GET /api/admin/agenda` | `ADMIN` | JSON da agenda: `inicio`, `fim` (até 31 dias) e `profissional` opcional |
| `GET /admin/relatorios` | `ADMIN` | Relatórios gerenciais por período (e filtro opcional por profissional): faturamento realizado/previsto, evolução diária, serviços mais procurados, taxas de faltas e cancelamentos e clientes recorrentes |
| `GET /admin/relatorios/exportar.csv` | `ADMIN` | Exportação em CSV (UTF-8 com BOM) do resumo, serviços, clientes recorrentes e agendamentos do período |
| `GET/POST /admin/servicos` | `ADMIN` | CRUD de serviços, duração, valores e disponibilidade |
| `GET/POST /admin/profissionais` | `ADMIN` | CRUD de profissionais e associação de serviços atendidos |
| `GET/POST /admin/profissionais/{id}/horarios` | `ADMIN` | Gestão das faixas semanais de horário de atendimento do profissional |
| `GET/POST /admin/bloqueios` | `ADMIN` | CRUD de bloqueios de agenda (gerais ou por profissional) |
| `GET/POST /admin/configuracoes` | `ADMIN` | Dados do estabelecimento (nome, descrição, endereço, WhatsApp, fuso e logo) e gestão de administradores |
| `GET /admin/estilo` | `ADMIN` | Página de referência dos tokens e componentes do design system |

Todos os formulários administrativos utilizam proteção CSRF habilitada automaticamente pelo Thymeleaf (`th:action`). Acessos sem autenticação a `/admin/**` redirecionam para `/login`; usuários autenticados sem papel `ADMIN` recebem status HTTP `403` com a tela `/acesso-negado`.

## Capturas de tela

### Login Google SSO (`/login`)

![Tela de login do painel administrativo](imagens/admin-login.png)

### Dashboard desktop com navegação lateral (`/admin`)

![Dashboard administrativo desktop com navegação lateral](imagens/admin-dashboard.png)

### Layout responsivo mobile com barra inferior (`/admin`)

![Dashboard administrativo mobile com barra inferior](imagens/admin-dashboard-mobile.png)

### Gestão de agendamentos (`/admin/agendamentos`)

![Tela de gestão de agendamentos com filtros, criação e ações](imagens/admin-agendamentos.png)

### CRUD de serviços e valores (`/admin/servicos`)

![Tela de serviços e valores](imagens/admin-servicos.png)

### CRUD de profissionais e horários (`/admin/profissionais`)

![Tela de profissionais e configuração de horários](imagens/admin-profissionais.png)

### CRUD de bloqueios de agenda (`/admin/bloqueios`)

![Tela de bloqueios de agenda](imagens/admin-bloqueios.png)

### Estado vazio ilustrado (`/admin/bloqueios`)

![Estado vazio ilustrado](imagens/admin-bloqueios-vazio.png)

### Configurações do estabelecimento (`/admin/configuracoes`)

![Tela de configurações do estabelecimento e administradores](imagens/admin-configuracoes.png)

Veja a auditoria de UX e as pendências de baixa prioridade em [UX_AUDITORIA.md](UX_AUDITORIA.md).

## Agenda (dia/semana)

![Agenda – dia](imagens/admin-agenda-dia.png)

![Agenda – detalhes do agendamento](imagens/admin-agenda-detalhes.png)

![Agenda – semana](imagens/admin-agenda-semana.png)

![Agenda – celular](imagens/admin-agenda-mobile.png)

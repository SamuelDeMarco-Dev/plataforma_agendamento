# Design system

Identidade visual voltada a beleza e estética (salão, manicure, estética): elegante, suave e simples.

## Arquivos

- `static/css/tokens.css`: design tokens (CSS custom properties) — paleta, tipografia, espaçamento, raios e sombras.
- `static/css/base.css`: componentes base com prefixo `ds-` (botões, campos, cards, chips, badges, alertas, tabelas, navegação, ícones de linha).
- `static/css/admin.css`: layout e complementos do painel administrativo sobre `tokens.css` e `base.css` (navegação lateral no desktop, barra inferior fixa no mobile, cards de métricas, estados vazios ilustrados e tabelas em cartões no celular).
- `static/css/agendar.css`: layout mobile-first e complementos da página pública `/agendar` sobre `tokens.css` e `base.css` (desacoplado de `admin.css`).
- Página de referência: `/admin/estilo` (somente admin), com todos os componentes.

## Tokens

| Grupo | Tokens |
|---|---|
| Cores | `--cor-fundo` (off-white), `--cor-nude`, `--cor-rose`, `--cor-destaque` (terracota), `--cor-texto` (grafite) e estados (sucesso, aviso, erro) |
| Tipografia | `--fonte-titulo` (Cormorant Garamond, fallback Georgia), `--fonte-texto` (Inter, fallback system-ui) |
| Espaço | `--espaco-1` a `--espaco-7` |
| Formas | `--raio-sm/md/lg/pilula`, `--sombra-sm/md` |

Contraste AA: grafite sobre off-white ≥ 12:1; branco sobre o destaque ≈ 6,3:1; texto suave ≈ 5,4:1. Foco visível em todos os controles; alvos de toque ≥ 44px.

## Personalização por estabelecimento

- **Logo:** a página e o painel admin usam `logoUrl` e `nome` das configurações do estabelecimento (#72).
- **Cor de destaque:** persistida na coluna `estabelecimento.cor_destaque` (migration `V12`, editável em `/admin/configuracoes`, formato `#rrggbb`). Quando definida, `/agendar` sobrescreve automaticamente `--cor-destaque`, `--cor-destaque-escura` e `--cor-destaque-suave` via `AdminFormatador.estiloCorDestaque`; quando vazia, vale o padrão terracota de `tokens.css`.

## Uso

```html
<link rel="stylesheet" href="/css/tokens.css">
<link rel="stylesheet" href="/css/base.css">
<body class="ds-pagina">
```

O design system está aplicado em todo o painel administrativo (`admin.css` reescrito sem CSS antigo) e na página pública `/agendar` (`agendar.css`, independente de `admin.css`).

## Capturas

### Referência de componentes (`/admin/estilo`)

![Referência do design system](imagens/admin-estilo.png)

### Página pública `/agendar` (#83)

#### Desktop

![Página pública de agendamento no desktop](imagens/agendar-desktop.png)

#### Mobile

![Página pública de agendamento no mobile](imagens/agendar-mobile.png)

#### Confirmação com resumo e botão para WhatsApp

![Tela de confirmação do agendamento com resumo e botão para WhatsApp](imagens/agendar-confirmacao.png)

### Login do cliente com Google (#104)

#### `/agendar` com o botão "Entrar com Google"

![Página de agendamento com o botão Entrar com Google no topo e na confirmação](imagens/agendar-login-google.png)

#### `/agendar` com cliente logado (dados preenchidos)

![Página de agendamento com nome e WhatsApp já preenchidos](imagens/agendar-logado.png)

#### Meus agendamentos (`/meus-agendamentos`)

![Área Meus agendamentos com perfil, próximos e anteriores](imagens/meus-agendamentos.png)

### Painel administrativo (#84)

#### Login (`/login`)

![Tela de login do painel administrativo](imagens/admin-login.png)

#### Dashboard desktop com navegação lateral (`/admin`)

![Dashboard administrativo desktop com navegação lateral](imagens/admin-dashboard.png)

#### Dashboard mobile com barra de navegação inferior (`/admin`)

![Dashboard administrativo mobile com navegação inferior](imagens/admin-dashboard-mobile.png)

#### Gestão de agendamentos (`/admin/agendamentos`)

![Gestão de agendamentos](imagens/admin-agendamentos.png)

#### Serviços e valores (`/admin/servicos`)

![Serviços e valores](imagens/admin-servicos.png)

#### Profissionais e horários (`/admin/profissionais`)

![Profissionais e horários](imagens/admin-profissionais.png)

#### Bloqueios de agenda e estado vazio ilustrado (`/admin/bloqueios`)

![Bloqueios de agenda](imagens/admin-bloqueios.png)

![Estado vazio ilustrado em bloqueios de agenda](imagens/admin-bloqueios-vazio.png)

#### Configurações do estabelecimento (`/admin/configuracoes`)

![Configurações do estabelecimento e administradores](imagens/admin-configuracoes.png)

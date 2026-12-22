# Design system

Identidade visual voltada a beleza e estética (salão, manicure, estética): elegante, suave e simples.

## Arquivos

- `static/css/tokens.css`: design tokens (CSS custom properties) — paleta, tipografia, espaçamento, raios e sombras.
- `static/css/base.css`: componentes base com prefixo `ds-` (botões, campos, cards, chips, badges, alertas, tabelas, navegação, ícones de linha).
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

- **Logo:** a página usa `logoUrl` das configurações do estabelecimento (#72).
- **Cor de destaque:** basta sobrescrever `--cor-destaque`, `--cor-destaque-escura` e `--cor-destaque-suave` em `:root` (ou em um contêiner). A persistência da cor nas configurações exige nova coluna/migração e fica para uma task própria.

## Uso

```html
<link rel="stylesheet" href="/css/tokens.css">
<link rel="stylesheet" href="/css/base.css">
<body class="ds-pagina">
```

O design system ainda não é aplicado às telas existentes (`admin.css` e `agendar.css` seguem inalterados).

## Capturas

Pendente: capturas de tela da página `/admin/estilo` (exigem login Google no ambiente executado), a serem adicionadas em `docs/imagens/`.

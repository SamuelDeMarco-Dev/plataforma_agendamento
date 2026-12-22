# Auditoria de UX (admin e /agendar)

Auditoria feita com Playwright (Chromium) em desktop (1440×900) e mobile (390×844), com a app no perfil `dev`
e o login local de admin (`admin`/`admin`). Cobre `/agendar`, `/login` e todas as telas de `/admin`,
com o banco vazio e com dados cadastrados, além de fluxos de erro de validação.

## Problemas e status

| # | Prioridade | Área | Problema | Status |
|---|---|---|---|---|
| 1 | Alta | Responsividade | No celular as tabelas (serviços, profissionais, bloqueios, agendamentos) eram cortadas na lateral: a coluna **Ações** (Editar/Remover/Cancelar) ficava fora da tela, sem indicação de rolagem. | Corrigido: tabelas viram cartões com rótulo por campo (`data-label`) em ≤ 720px |
| 2 | Alta | Feedback | Ações destrutivas (Remover, Cancelar, Faltou) executavam com um único toque, sem confirmação. | Corrigido: `data-confirm` + `admin.js` (confirmação nativa) |
| 3 | Média | Acessibilidade | Sem indicador de foco visível em links/botões/abas; sem *skip link*; aba ativa sem `aria-current`. | Corrigido |
| 4 | Média | Navegação | Abas do admin cortadas no celular ("Pro…") e a aba ativa podia ficar fora da área visível. | Corrigido: aba ativa centralizada via `scrollIntoView` |
| 5 | Média | Estado vazio | Em `/admin/agendamentos` sem cadastros, o formulário "Novo agendamento" aparecia com selects vazios, sem orientar o que fazer. | Corrigido: aviso com links para serviços/profissionais e cadastro rápido de cliente |
| 6 | Média | Toque | Botões pequenos (`Sair` 29px, links do rodapé 19px de altura). | Corrigido: `btn-sm` com 36px mínimo no celular; rodapé com área maior |
| 7 | Média | Feedback (/agendar) | Botão "Confirmar agendamento" desabilitado e esmaecido sem explicar o motivo. | Corrigido: dica contextual acima do botão |
| 8 | Baixa | Textos | Plural incorreto ("1 itens", "1 profissionais"). | Corrigido (#75): concordância singular/plural via `AdminFormatador.contagem` em todas as telas admin e `/agendar` |
| 9 | Baixa | Formulários | Campos de data usam o formato do navegador (`mm/dd/yyyy` em locale en-US); sem máscara pt-BR. | Corrigido (#75): locale fixo `pt_BR` no servidor (`spring.web.locale=pt_BR`), formatação centralizada de datas/horas pt-BR em `AdminFormatador` e resumo pt-BR dos filtros de data ativos |
| 10 | Baixa | Feedback | Após erro de validação o foco/scroll não vai ao primeiro campo inválido (há `.field-error`, mas sem resumo no topo). | Corrigido (#75): resumo de erro no topo do formulário, `aria-invalid`/`is-invalid` nos campos inválidos e foco/rolagem automáticos no primeiro campo com erro (`admin.js` e `agendar.js`) |
| 11 | Baixa | Login | Em dev sem Google configurado, a mensagem cita variáveis de ambiente (adequado a dev, mas não deve aparecer em produção). | Corrigido (#75): mensagens da tela de login sem jargão de variáveis de ambiente |

Sem problemas encontrados: um `h1` por página, `lang="pt-BR"`, todos os campos com `label`, sem imagens sem `alt`,
sem erros de console e sem rolagem horizontal da página.

## Antes e depois (mobile, `/admin/profissionais`)

Antes: coluna de ações cortada.

![Antes](imagens/ux-mobile-profissionais-antes.png)

Depois: cartões com todas as informações e ações visíveis, aba ativa centralizada.

![Depois](imagens/ux-mobile-profissionais-depois.png)

## Testes

- Unitários (`AdminFormatadorTest`): pluralização (`contagem`) e formatação pt-BR de datas e horas.
- MVC (`AdminUiControllerTest`): `aria-current`, *skip link*, pluralização, datas/horas pt-BR (incluindo filtros ativos), `aria-invalid` + resumo de erro de validação e tela de login sem jargão de variáveis de ambiente.
- E2E (`AdminE2ETest`, `AgendamentoPublicoE2ETest`): confirmação ao cancelar (recusar mantém o agendamento), tabela em cartões no celular com ação visível e `aria-current`, orientação de estado vazio, *skip link* e foco automático no primeiro campo com erro de validação.

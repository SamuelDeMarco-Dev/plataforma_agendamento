# Regras para agentes de IA

Estas regras valem para qualquer agente (Claude Code, Codex, etc.) que trabalhe neste repositório.
Leia também o [CONTRIBUTING.md](CONTRIBUTING.md).

## Obrigatório

- **Uma issue por tarefa.** Trabalhe apenas no escopo da issue `#N` recebida; edite só o necessário.
- **Branch:** `task/<N>-<slug>`, criada a partir da base indicada
  (`git fetch origin && git checkout -b task/<N>-<slug> origin/<base>`).
- **Commits:** `<tipo> task#<N>: <descrição>` (`feat`, `fix`, `docs`, `refactor`, `test`, `chore`, `ci`).
- **Verificação:** rode `./mvnw -q verify` antes do push e inclua o resultado como evidência no PR.
  Se não for possível rodar, explique o motivo no PR.
- **Pull Request:** aberto para `main`, usando o template, com `Closes #<N>` no corpo e a
  seção `## Documentação` preenchida.
- **NUNCA faça merge** de PRs, nem force-push em `main`. O merge é exclusivo do mantenedor.

## Proibido

- Alterar arquivos fora do escopo da issue.
- Commitar segredos (`.env`, credenciais).
- Pular hooks ou testes (`-DskipTests`, `--no-verify`) para fazer o build passar.

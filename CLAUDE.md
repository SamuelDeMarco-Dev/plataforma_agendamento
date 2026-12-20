# CLAUDE.md

Siga integralmente as regras de [AGENTS.md](AGENTS.md) e o fluxo de [CONTRIBUTING.md](CONTRIBUTING.md).

Resumo:

- Branch `task/<N>-<slug>`; commits `<tipo> task#<N>: <descrição>`.
- Evidência: `./mvnw -q verify` antes de abrir o PR.
- PR para `main` com `Closes #<N>` e seção `## Documentação`.
- Merge apenas com `gh pr merge --merge --delete-branch` após CI `verify` verde; nunca com `--admin` nem force-push em `main`.

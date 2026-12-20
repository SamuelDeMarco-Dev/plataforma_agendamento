# Contribuindo

## Fluxo de trabalho

1. Cada tarefa corresponde a uma issue no GitHub (`#N`).
2. Crie uma branch a partir da base indicada na issue (normalmente `main`):
   `task/<N>-<slug>` — ex.: `task/5-padrao-contribuicao`.
3. Faça commits seguindo a convenção abaixo.
4. Rode `./mvnw -q verify` antes de abrir o PR.
5. Abra um PR para `main` usando o template (`.github/pull_request_template.md`),
   com `Closes #N` no corpo e a seção **Documentação** preenchida.
6. Após CI `verify` verde, agentes podem fazer merge com `gh pr merge --merge --delete-branch`; nunca com `--admin` nem force-push em `main`.

## Convenção de commits

```
<tipo> task#<N>: <descrição curta no imperativo>
```

Tipos aceitos:

| Tipo       | Uso                                              |
|------------|--------------------------------------------------|
| `feat`     | Nova funcionalidade                              |
| `fix`      | Correção de bug                                  |
| `docs`     | Apenas documentação                              |
| `refactor` | Refatoração sem mudança de comportamento         |
| `test`     | Adição ou ajuste de testes                       |
| `chore`    | Manutenção, build, dependências, configuração    |
| `ci`       | Pipelines de integração contínua                 |

Exemplos:

```
feat task#3: adiciona endpoint de criação de agendamento
docs task#5: adiciona CONTRIBUTING.md e template de PR
fix task#4: corrige validação de horário sobreposto
```

## Documentação obrigatória

Todo PR deve descrever, na seção **Documentação**, o que foi documentado ou
alterado. Se nenhuma documentação foi necessária, justifique.

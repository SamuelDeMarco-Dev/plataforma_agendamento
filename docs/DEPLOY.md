# Deploy na VPS (Hostinger)

A aplicação roda em **https://agenda.chimbadev.tech**, numa VPS compartilhada com outro
projeto. Ela não ocupa as portas 80/443 nem a 5432 do host:

```
internet → nginx do host (80/443, TLS Let's Encrypt) → 127.0.0.1:8080 → container agendamento-app
                                                                          └─ agendamento-postgres (rede interna, sem porta no host)
```

## Como funciona o pipeline

1. Push na `main` ou tag `v*` → workflow **Docker image** publica a imagem no GHCR
   (`ghcr.io/samueldemarco-dev/plataforma_agendamento`).
2. Workflow **Deploy VPS** (`.github/workflows/deploy.yml`):
   - **automático** quando a imagem de uma **tag `v*`** é publicada;
   - **manual** em *Actions → Deploy VPS → Run workflow*, informando a tag da imagem
     (`latest`, `v1.0.0`, `sha-abc1234`).
   - Push na `main` **não** faz deploy.
3. O workflow envia `docker-compose.prod.yml`, `deploy/remote-deploy.sh` e um `.env`
   (gerado a partir dos Secrets, permissão 600) para `/opt/agendamento`, faz `pull` da
   imagem, `docker compose -p agendamento up -d`, espera o healthcheck e testa
   `https://agenda.chimbadev.tech/actuator/health`.
4. **Resiliência e timeouts:** o job tem timeout explícito de 15 min (com limites por etapa),
   `ssh-keyscan` usa `-T 15` e até 5 tentativas com espera progressiva (5s a 20s), `ssh`/`scp`
   usam `ConnectTimeout=15`/`ServerAliveInterval=15` e até 5 tentativas em falhas de conexão
   (no deploy remoto, apenas em erro de transporte SSH código `255`), e o smoke test `curl`
   usa `--connect-timeout 10 --max-time 15`.

Para lançar uma versão: `git tag v1.0.0 && git push origin v1.0.0`.

**Rollback:** rode o *Deploy VPS* manualmente com a tag anterior (ex.: `v0.9.0` ou `sha-...`).

## GitHub Secrets (Settings → Secrets and variables → Actions)

| Secret | Conteúdo |
|---|---|
| `VPS_HOST` | IP da VPS |
| `VPS_USER` | usuário SSH (`root`) |
| `VPS_SSH_KEY` | chave privada ed25519 autorizada em `~/.ssh/authorized_keys` da VPS |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | credencial OAuth (Aplicativo da Web) |
| `ADMIN_EMAILS` | e-mails admin, separados por vírgula |
| `POSTGRES_PASSWORD` | senha do banco de produção |

O login no GHCR usa o `GITHUB_TOKEN` do próprio workflow.

## Preparação única da VPS (já executada)

1. Docker + Compose instalados.
2. SSH: chave de deploy em `/root/.ssh/authorized_keys` e
   `/etc/ssh/sshd_config.d/00-root-key.conf` com `PermitRootLogin prohibit-password`.
3. DNS: registro **A** `agenda` → IP da VPS.
4. Google Cloud: URI de retorno `https://agenda.chimbadev.tech/login/oauth2/code/google`.
5. nginx + certificado:
   ```bash
   cp deploy/nginx/agenda.chimbadev.tech.conf /etc/nginx/sites-available/
   ln -s /etc/nginx/sites-available/agenda.chimbadev.tech.conf /etc/nginx/sites-enabled/
   nginx -t && systemctl reload nginx
   certbot --nginx -d agenda.chimbadev.tech --redirect
   ```

## Operação na VPS

```bash
cd /opt/agendamento
docker compose -p agendamento -f docker-compose.prod.yml ps
docker logs -f agendamento-app
# backup manual imediato (além do automático)
docker exec agendamento-backup bash /scripts/backup.sh once
```

## Backup automático do PostgreSQL

O serviço `backup` (`agendamento-backup`, imagem `postgres:16`) roda `deploy/backup/backup.sh`:
um `pg_dump` comprimido (`.sql.gz`) por dia às **03:00** (`America/Sao_Paulo`), no volume
próprio `postgres-backups` (separado de `postgres-data`; o deploy nunca remove volumes).

- `diario/`: últimos **7** dumps; `semanal/`: cópia do dump de domingo, últimos **4**.
- Variáveis opcionais no `.env`: `BACKUP_HORA` (HH:MM), `BACKUP_TZ`, `BACKUP_RETENCAO_DIARIOS`,
  `BACKUP_RETENCAO_SEMANAIS`.
- **Cópia off-site (desligada por padrão):** defina `BACKUP_OFFSITE_DEST=usuario@host:/caminho`
  (requer `rsync` e chave SSH no container; ignorada com aviso se indisponível).
- O workflow de deploy envia os scripts para `/opt/agendamento/deploy/backup/` e o
  `remote-deploy.sh` garante o serviço com `up -d backup`.

```bash
docker logs agendamento-backup                                   # agenda e últimos backups
docker exec agendamento-backup ls -l /backups/diario /backups/semanal
```

### Restauração (passo a passo)

O `restore.sh` restaura em um banco **novo** e se recusa a tocar no banco em uso.

```bash
cd /opt/agendamento
# 1. escolha o arquivo
docker exec agendamento-backup ls /backups/diario
# 2. restaure em agendamento_restore (ou outro nome)
docker exec agendamento-backup bash /scripts/restore.sh /backups/diario/agendamento-AAAAMMDD-HHMMSS.sql.gz
# 3. confira os dados
docker exec agendamento-postgres psql -U agendamento -d agendamento_restore -c '\dt'
```

Para substituir o banco de produção (desastre): pare a app (`docker stop agendamento-app`),
renomeie o banco atual (`ALTER DATABASE agendamento RENAME TO agendamento_antigo;` conectado a
`postgres`), renomeie `agendamento_restore` para `agendamento`, e suba a app (`docker start
agendamento-app`). Só descarte `agendamento_antigo` após validar.

Testar localmente: `docker compose -f docker-compose.prod.yml up -d postgres backup`, crie dados,
rode `backup.sh once` e `restore.sh` como acima.

O perfil `prod` (`application-prod.properties`) lê o banco de `DB_URL`/`DB_USERNAME`/`DB_PASSWORD`
e usa `server.forward-headers-strategy=framework`, para que a URL de retorno do OAuth2 seja
gerada com `https://agenda.chimbadev.tech` atrás do nginx.

## Monitoramento

O workflow **Monitoramento** (`.github/workflows/monitoramento.yml`) roda a cada 15 minutos
(`*/15 * * * *`) e também pode ser disparado manualmente em *Actions → Monitoramento → Run workflow*:

- Consulta `https://agenda.chimbadev.tech/actuator/health` (até 3 tentativas com intervalo de 10s
  e timeout explícito), exigindo HTTP `200` e JSON com `"status": "UP"`.
- **Quando falha:** cria automaticamente a label `incidente` (caso não exista), abre uma issue com
  o diagnóstico e o link da execução — ou comenta na issue `incidente` já aberta se o problema
  persistir — e encerra o job com falha para visibilidade no Actions.
- **Quando normaliza:** comenta os dados da recuperação e fecha automaticamente a(s) issue(s)
  aberta(s) com a label `incidente`.

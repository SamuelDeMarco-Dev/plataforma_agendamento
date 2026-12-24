# Deploy na VPS (Hostinger)

A aplicação roda em **https://agenda.chimbadev.tech**, numa VPS compartilhada com outro
projeto. Ela não ocupa as portas 80/443 nem a 5432 do host:

```
internet → nginx do host (80/443, TLS Let's Encrypt) → 127.0.0.1:8080 → container agendamento-app
                                                                          └─ agendamento-postgres (rede interna, sem porta no host)
```

## Como funciona o pipeline (deploy pull)

A VPS **busca** a versão nova sozinha; o GitHub não entra mais na VPS por SSH (o
`ssh-keyscan` falhava de forma intermitente nos releases v1.2.0 e v1.3.0).

1. Push na `main` ou tag `v*` → workflow **Docker image** publica a imagem no GHCR
   (`ghcr.io/samueldemarco-dev/plataforma_agendamento`). Ao publicar uma **tag `v*`**, a tag
   móvel **`stable`** passa a apontar para ela (a `main` só atualiza `latest`).
2. Na VPS, o timer `agendamento-deploy-pull.timer` roda a cada ~3 min o
   `/opt/agendamento/deploy-pull.sh`, que:
   - consulta o digest remoto de `…:stable` de forma determinística (`docker buildx imagetools inspect`;
     fallback: HEAD no manifest do GHCR, header `Docker-Content-Digest`) — nunca pelos `RepoDigests` da
     imagem local, que acumulam vários digests sem ordem garantida — e compara com o que está em produção;
   - sem mudança: registra `sem mudança (digest …)` no log no máximo a cada hora (`SEM_MUDANCA_LOG_INTERVALO`, 3600 s);
   - se mudou, baixa `…@<digest>`;
   - se mudou: **backup do Postgres** (`backup.sh once`, em `/backups/pre-deploy`; se falhar, o mesmo digest só é retentado após `BACKUP_BACKOFF`, 30 min), grava `APP_IMAGE=<repo>@<digest>`
     no `.env` e roda `docker compose -p agendamento … up -d --no-build app`;
   - **health check** em `http://127.0.0.1:8080/actuator/health` (até ~2,5 min); se falhar,
     **volta ao digest anterior**, registra o motivo, marca o digest como falho (não repete) e,
     se houver token de incidente, abre uma issue `incidente`.
3. O script só toca no compose project `agendamento`: nginx, portas (app só em
   `127.0.0.1:8080`) e o pfm não são alterados.
4. Workflow **Deploy VPS** = *promover versão*: *Actions → Deploy VPS → Run workflow* com uma
   tag existente (`v1.3.0`, `sha-…`) move `stable` para ela. Sem SSH.

Para lançar uma versão: `git tag v1.0.0 && git push origin v1.0.0` (a VPS aplica sozinha).

### Instalação na VPS (única, idempotente)

Pré-requisitos: `/opt/agendamento/.env` já existente (gerado no deploy anterior; vide
`APP_PORT=127.0.0.1:8080`, `SPRING_PROFILES_ACTIVE=prod`, senhas) e um token clássico do
GitHub **somente `read:packages`**.

```bash
git clone https://github.com/SamuelDeMarco-Dev/plataforma_agendamento.git /tmp/agendamento && cd /tmp/agendamento
install -m 600 /dev/null /root/ghcr-token && cat > /root/ghcr-token   # cole o token e Ctrl+D
GHCR_USER=<usuario-github> GHCR_TOKEN_FILE=/root/ghcr-token bash scripts/vps/instalar-deploy-pull.sh
shred -u /root/ghcr-token
```

O instalador copia o script, o compose e os scripts de backup para `/opt/agendamento`, instala
a unit/timer systemd e a rotação de log, grava o token em `/etc/agendamento/ghcr-token`
(permissão 600, fora do git) e habilita o timer. Pode ser reexecutado para atualizar.
Configuração opcional em `/etc/agendamento/deploy-pull.env` (`DEPLOY_TAG`, `BACKUP_OBRIGATORIO`,
`HEALTH_TENTATIVAS`…). Para issue automática de incidente, grave um token com escopo mínimo de
issues em `/etc/agendamento/incident-token` (600) — opcional.

> **Atualizar o agente na VPS:** reexecute o instalador (comando acima); ele reinstala `deploy-pull.sh`.

### Operação do deploy pull

```bash
systemctl list-timers agendamento-deploy-pull.timer        # próxima execução
systemctl start agendamento-deploy-pull.service            # forçar um ciclo agora
cat /var/lib/agendamento-deploy/status.json                # versão em produção/estado (ok|atualizando|rollback|erro)
tail -f /var/log/agendamento-deploy.log                    # log (rotação semanal, 8 arquivos)
journalctl -u agendamento-deploy-pull.service -n 50
```

**Voltar versão:** (a) promova a tag anterior pelo workflow *Deploy VPS*; ou (b) na VPS,
fixe uma tag: `echo v1.2.0 > /var/lib/agendamento-deploy/tag` (volte ao `stable` removendo o
arquivo). Um digest que falhou no health check fica em `/var/lib/agendamento-deploy/failed` e
só é tentado de novo quando `stable` apontar para outro digest.

**Rollback manual de emergência:** edite `APP_IMAGE` no `.env` e rode
`docker compose -p agendamento -f docker-compose.prod.yml up -d --no-build app`.

### Modo SSH (alternativa manual)

O workflow **Deploy VPS (SSH manual)** (`deploy-ssh.yml`, só `workflow_dispatch`) mantém o
fluxo antigo (envio do compose/.env via SSH + `remote-deploy.sh`), com os Secrets abaixo.
Use apenas se o agente pull estiver indisponível.

### Testes

`tests/vps/test-backup.sh` cobre o backup (exit code, retenção, 10 ciclos de deploy sem apagar o diário). `tests/vps/test-deploy-pull.sh` simula o ciclo (deploy, sem mudança, rollback, backup falho,
GHCR fora, imagem local com vários RepoDigests, log de "sem mudança", instalador) com `docker`/`curl` falsos; roda no job `shell` do CI junto do
ShellCheck.

## GitHub Secrets (modo SSH manual)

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

- `diario/`: o último dump de cada um dos **7** últimos dias; `semanal/`: cópia do dump de
  domingo (ou do primeiro diário, se vazio), últimas **4**; `pre-deploy/`: um dump por deploy
  (`backup.sh once`), só os **5** mais recentes, sem afetar diário/semanal.
- Variáveis opcionais no `.env`: `BACKUP_HORA` (HH:MM), `BACKUP_TZ`, `BACKUP_RETENCAO_DIARIOS`,
  `BACKUP_RETENCAO_SEMANAIS`, `RETENCAO_PRE_DEPLOY`.
- **Cópia off-site (desligada por padrão):** defina `BACKUP_OFFSITE_DEST=usuario@host:/caminho`
  (requer `rsync` e chave SSH no container; ignorada com aviso se indisponível).
- O workflow de deploy envia os scripts para `/opt/agendamento/deploy/backup/` e o
  `remote-deploy.sh` garante o serviço com `up -d backup`.

```bash
docker logs agendamento-backup                                   # agenda e últimos backups
docker exec agendamento-backup ls -l /backups/diario /backups/semanal /backups/pre-deploy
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

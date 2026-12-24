#!/usr/bin/env bash
# Agente de deploy "pull": roda na VPS (timer systemd) e aplica sozinho a imagem nova.
#   1. Consulta o GHCR pela tag desejada (padrão: "stable", movida pelo workflow Deploy VPS).
#   2. Se o digest mudou: backup do Postgres -> compose up -> health check.
#   3. Se o health check falhar: volta ao digest anterior, registra o motivo e não repete
#      a tentativa com o mesmo digest.
# Só toca no compose project "agendamento" (nada de nginx, portas ou outros projetos).
# Configuração por variáveis de ambiente (ver /etc/agendamento/deploy-pull.env).
set -euo pipefail

DEPLOY_DIR="${DEPLOY_DIR:-/opt/agendamento}"
STATE_DIR="${STATE_DIR:-/var/lib/agendamento-deploy}"
LOG_FILE="${LOG_FILE:-/var/log/agendamento-deploy.log}"
IMAGE_REPO="${IMAGE_REPO:-ghcr.io/samueldemarco-dev/plataforma_agendamento}"
DEPLOY_TAG="${DEPLOY_TAG:-stable}"
GHCR_USER="${GHCR_USER:-}"
GHCR_TOKEN_FILE="${GHCR_TOKEN_FILE:-/etc/agendamento/ghcr-token}"
HEALTH_URL="${HEALTH_URL:-http://127.0.0.1:8080/actuator/health}"
HEALTH_TENTATIVAS="${HEALTH_TENTATIVAS:-30}"
HEALTH_INTERVALO="${HEALTH_INTERVALO:-5}"
BACKUP_OBRIGATORIO="${BACKUP_OBRIGATORIO:-1}"
# Espera (s) antes de tentar de novo o mesmo digest após falha do backup pré-deploy.
BACKUP_BACKOFF="${BACKUP_BACKOFF:-1800}"
# Intervalo mínimo (s) entre linhas de log "sem mudança".
SEM_MUDANCA_LOG_INTERVALO="${SEM_MUDANCA_LOG_INTERVALO:-3600}"
COMPOSE_PROJECT="${COMPOSE_PROJECT:-agendamento}"
COMPOSE_FILE="${COMPOSE_FILE:-docker-compose.prod.yml}"
# Opcional: abre issue "incidente" quando ocorre rollback (token com escopo mínimo de issues).
INCIDENT_TOKEN_FILE="${INCIDENT_TOKEN_FILE:-/etc/agendamento/incident-token}"
INCIDENT_REPO="${INCIDENT_REPO:-SamuelDeMarco-Dev/plataforma_agendamento}"
GITHUB_API="${GITHUB_API:-https://api.github.com}"

log() {
  local linha
  linha="[deploy-pull $(date '+%F %T %Z')] $*"
  echo "$linha"
  echo "$linha" >> "$LOG_FILE" 2>/dev/null || true
}

compose() {
  (cd "$DEPLOY_DIR" && docker compose -p "$COMPOSE_PROJECT" -f "$COMPOSE_FILE" "$@")
}

# Escreve o status de forma atômica (lido por monitoramento/operador).
escrever_status() {
  local estado="$1" digest="$2" detalhe="${3:-}"
  detalhe="${detalhe//\"/\'}"
  printf '{"estado":"%s","tag":"%s","digest":"%s","detalhe":"%s","atualizado_em":"%s"}\n' \
    "$estado" "$TAG" "$digest" "$detalhe" "$(date -u '+%FT%TZ')" > "$STATE_DIR/status.json.tmp"
  mv -f "$STATE_DIR/status.json.tmp" "$STATE_DIR/status.json"
}

abrir_incidente() {
  local titulo="$1" corpo="$2"
  [ -r "$INCIDENT_TOKEN_FILE" ] || return 0
  local token payload
  token="$(tr -d '[:space:]' < "$INCIDENT_TOKEN_FILE")"
  corpo="${corpo//\"/\'}"
  payload="{\"title\":\"${titulo}\",\"body\":\"${corpo}\",\"labels\":[\"incidente\"]}"
  curl -fsS --max-time 20 -X POST \
    -H "Authorization: Bearer ${token}" -H "Accept: application/vnd.github+json" \
    -d "$payload" "${GITHUB_API}/repos/${INCIDENT_REPO}/issues" >/dev/null \
    || log "aviso: não foi possível abrir a issue de incidente"
}

app_image_atual_env() {
  grep -E '^APP_IMAGE=' "$DEPLOY_DIR/.env" 2>/dev/null | tail -n 1 | cut -d= -f2- || true
}

definir_app_image() {
  local ref="$1" tmp
  tmp="$(mktemp "$DEPLOY_DIR/.env.XXXXXX")"
  { grep -vE '^APP_IMAGE=' "$DEPLOY_DIR/.env" 2>/dev/null || true; echo "APP_IMAGE=${ref}"; } > "$tmp"
  chmod 600 "$tmp"
  mv -f "$tmp" "$DEPLOY_DIR/.env"
}

aguardar_saudavel() {
  local i
  local i=0
  while [ "$i" -lt "$HEALTH_TENTATIVAS" ]; do
    i=$((i + 1))
    if curl -fsS --max-time 5 "$HEALTH_URL" >/dev/null 2>&1; then
      return 0
    fi
    sleep "$HEALTH_INTERVALO"
  done
  return 1
}

# Registra "sem mudança" no máximo a cada SEM_MUDANCA_LOG_INTERVALO segundos (padrão 1 h).
log_sem_mudanca() {
  local agora ultimo=0
  agora="$(date +%s)"
  [ -s "$STATE_DIR/ultimo_log_sem_mudanca" ] && ultimo="$(cat "$STATE_DIR/ultimo_log_sem_mudanca")"
  if [ $((agora - ultimo)) -ge "$SEM_MUDANCA_LOG_INTERVALO" ]; then
    log "$1"
    echo "$agora" > "$STATE_DIR/ultimo_log_sem_mudanca"
  fi
}

# Imprime o digest (sha256:...) que a tag aponta hoje no registry.
digest_remoto() {
  local d=""
  d="$(docker buildx imagetools inspect --format '{{.Manifest.Digest}}' "${IMAGE_REPO}:${TAG}" 2>/dev/null)" || d=""
  d="$(printf '%s' "$d" | tr -d '[:space:]')"
  if [[ "$d" != sha256:* ]]; then
    d="$(digest_remoto_http)" || d=""
  fi
  [[ "$d" == sha256:* ]] || return 1
  printf '%s\n' "$d"
}

# Fallback sem o plugin buildx: HEAD no manifest (token anônimo ou com o GHCR_TOKEN_FILE).
digest_remoto_http() {
  local host="${IMAGE_REPO%%/*}" path="${IMAGE_REPO#*/}" auth=() tok
  if [ -r "$GHCR_TOKEN_FILE" ] && [ -n "$GHCR_USER" ]; then
    auth=(-u "${GHCR_USER}:$(tr -d '[:space:]' < "$GHCR_TOKEN_FILE")")
  fi
  tok="$(curl -fsS --max-time 20 "${auth[@]}" "https://${host}/token?service=${host}&scope=repository:${path}:pull" 2>/dev/null \
    | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')" || return 1
  [ -n "$tok" ] || return 1
  curl -fsSI --max-time 20 -H "Authorization: Bearer ${tok}" \
    -H 'Accept: application/vnd.oci.image.index.v1+json, application/vnd.docker.distribution.manifest.list.v2+json, application/vnd.oci.image.manifest.v1+json, application/vnd.docker.distribution.manifest.v2+json' \
    "https://${host}/v2/${path}/manifests/${TAG}" 2>/dev/null \
    | tr -d '\r' | awk 'tolower($1)=="docker-content-digest:" {print $2; exit}'
}

aplicar() {
  local ref="$1"
  definir_app_image "$ref"
  compose up -d --no-build app
}

main() {
  mkdir -p "$STATE_DIR"
  chmod 700 "$STATE_DIR"

  # Evita execuções concorrentes (flock existe na VPS Linux).
  if command -v flock >/dev/null 2>&1; then
    exec 9> "$STATE_DIR/lock"
    flock -n 9 || { log "outra execução em andamento; saindo"; return 0; }
  fi

  # Tag fixada manualmente (rollback/promoção local) tem prioridade sobre o padrão.
  TAG="$DEPLOY_TAG"
  if [ -s "$STATE_DIR/tag" ]; then
    TAG="$(tr -d '[:space:]' < "$STATE_DIR/tag")"
  fi

  # Login no GHCR em diretório de credenciais próprio (não interfere no pfm).
  export DOCKER_CONFIG="$STATE_DIR/docker"
  mkdir -p "$DOCKER_CONFIG"
  if [ -r "$GHCR_TOKEN_FILE" ] && [ -n "$GHCR_USER" ]; then
    docker login ghcr.io -u "$GHCR_USER" --password-stdin < "$GHCR_TOKEN_FILE" >/dev/null 2>&1 \
      || { log "falha no login do GHCR"; escrever_status erro "" "login GHCR falhou"; return 1; }
  fi

  # Digest remoto da tag, de forma determinística (nunca via RepoDigests da imagem local,
  # que acumula vários digests sem ordem garantida).
  local novo_digest novo
  if ! novo_digest="$(digest_remoto)" || [ -z "$novo_digest" ]; then
    log "falha ao consultar ${IMAGE_REPO}:${TAG} (rede ou GHCR indisponível); tentarei de novo no próximo ciclo"
    return 0
  fi
  novo="${IMAGE_REPO}@${novo_digest}"

  local atual="" falho=""
  [ -s "$STATE_DIR/current" ] && atual="$(cat "$STATE_DIR/current")"
  [ -s "$STATE_DIR/failed" ] && falho="$(cat "$STATE_DIR/failed")"

  if [ "$novo" = "$atual" ]; then
    log_sem_mudanca "sem mudança (digest ${novo_digest})"
    return 0
  fi
  if [ "$novo" = "$falho" ]; then
    log_sem_mudanca "digest ${novo_digest} já falhou antes; aguardando versão nova"
    return 0
  fi

  # Backup falhou para este digest: só tenta de novo depois do backoff (ou com digest novo).
  if [ -s "$STATE_DIR/backup_pendente" ]; then
    local p_digest p_ate
    read -r p_digest p_ate < "$STATE_DIR/backup_pendente" || true
    if [ "$novo" = "$p_digest" ] && [ "$(date +%s)" -lt "${p_ate:-0}" ]; then
      return 0
    fi
  fi

  if ! docker pull -q "$novo" >/dev/null 2>&1; then
    log "falha ao baixar ${novo}; tentarei de novo no próximo ciclo"
    return 0
  fi

  local anterior="${atual:-$(app_image_atual_env)}"
  log "nova versão detectada (${TAG}): ${novo} (anterior: ${anterior:-nenhuma})"
  escrever_status atualizando "$novo" "aplicando"

  if docker ps --format '{{.Names}}' | grep -qx 'agendamento-backup'; then
    local saida_backup
    if ! saida_backup="$(docker exec agendamento-backup bash /scripts/backup.sh once 2>&1)"; then
      log "saída do backup: $(echo "$saida_backup" | tail -n 5 | tr '\n' '|')"
      if [ "$BACKUP_OBRIGATORIO" = "1" ]; then
        echo "$novo $(($(date +%s) + BACKUP_BACKOFF))" > "$STATE_DIR/backup_pendente"
        log "backup pré-deploy falhou; atualização abortada (nova tentativa em ${BACKUP_BACKOFF}s)"
        escrever_status erro "$atual" "backup pré-deploy falhou"
        return 1
      fi
      log "aviso: backup pré-deploy falhou (BACKUP_OBRIGATORIO=0), seguindo"
    else
      rm -f "$STATE_DIR/backup_pendente"
      log "backup pré-deploy concluído"
    fi
  elif [ "$BACKUP_OBRIGATORIO" = "1" ] && [ -n "$anterior" ]; then
    log "container agendamento-backup não está rodando; atualização abortada"
    escrever_status erro "$atual" "container de backup ausente"
    return 1
  fi

  if aplicar "$novo" && aguardar_saudavel; then
    echo "$novo" > "$STATE_DIR/current"
    rm -f "$STATE_DIR/failed"
    escrever_status ok "$novo" "versão em produção"
    log "versão aplicada com sucesso: ${novo}"
    docker image prune -f >/dev/null 2>&1 || true
    return 0
  fi

  log "health check falhou para ${novo}; iniciando rollback"
  echo "$novo" > "$STATE_DIR/failed"
  if [ -n "$anterior" ]; then
    aplicar "$anterior" || true
    if aguardar_saudavel; then
      escrever_status rollback "$anterior" "rollback automático: ${novo} não ficou saudável"
      log "rollback concluído para ${anterior}"
    else
      escrever_status erro "$anterior" "rollback também não ficou saudável"
      log "ERRO: rollback para ${anterior} também não ficou saudável"
    fi
  else
    escrever_status erro "" "sem versão anterior para rollback"
    log "ERRO: sem versão anterior para rollback"
  fi
  abrir_incidente "Rollback automático do deploy pull" \
    "A versão ${novo} (tag ${TAG}) não passou no health check e foi revertida para ${anterior:-nenhuma}."
  return 1
}

main "$@"

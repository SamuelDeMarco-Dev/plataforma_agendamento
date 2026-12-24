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

  if ! docker pull -q "${IMAGE_REPO}:${TAG}" >/dev/null 2>&1; then
    log "falha ao consultar ${IMAGE_REPO}:${TAG} (rede ou GHCR indisponível); tentarei de novo no próximo ciclo"
    return 0
  fi

  local novo
  novo="$(docker image inspect --format '{{range .RepoDigests}}{{println .}}{{end}}' "${IMAGE_REPO}:${TAG}" \
    | grep "^${IMAGE_REPO}@" | head -n 1 || true)"
  if [ -z "$novo" ]; then
    log "não foi possível obter o digest de ${IMAGE_REPO}:${TAG}"
    return 1
  fi

  local atual="" falho=""
  [ -s "$STATE_DIR/current" ] && atual="$(cat "$STATE_DIR/current")"
  [ -s "$STATE_DIR/failed" ] && falho="$(cat "$STATE_DIR/failed")"

  if [ "$novo" = "$atual" ]; then
    return 0
  fi
  if [ "$novo" = "$falho" ]; then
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

#!/usr/bin/env bash
# Backup do PostgreSQL. Executa no container "backup" (imagem postgres:16).
#   backup.sh once   -> gera um dump agora, aplica a retenção e sai
#   backup.sh        -> loop: aguarda BACKUP_HORA (HH:MM, fuso TZ) e gera um dump por dia
# Arquivos: ${BACKUP_DIR}/diario/agendamento-AAAAMMDD-HHMMSS.sql.gz
#           ${BACKUP_DIR}/semanal/... (cópia do dump de domingo)
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-/backups}"
BACKUP_HORA="${BACKUP_HORA:-03:00}"
RETENCAO_DIARIOS="${RETENCAO_DIARIOS:-7}"
RETENCAO_SEMANAIS="${RETENCAO_SEMANAIS:-4}"
PGHOST="${PGHOST:-postgres}"
PGDATABASE="${PGDATABASE:-agendamento}"
PGUSER="${PGUSER:-agendamento}"
export PGHOST PGDATABASE PGUSER

log() { echo "[backup $(date '+%F %T %Z')] $*"; }

# Mantém apenas os $2 arquivos mais recentes de $1.
aplicar_retencao() {
  local dir="$1" manter="$2"
  # shellcheck disable=SC2012
  ls -1t "$dir"/agendamento-*.sql.gz 2>/dev/null | tail -n +"$((manter + 1))" | while read -r f; do
    log "removendo backup antigo: $f"
    rm -f -- "$f"
  done
}

fazer_backup() {
  mkdir -p "$BACKUP_DIR/diario" "$BACKUP_DIR/semanal"
  local nome="agendamento-$(date +%Y%m%d-%H%M%S).sql.gz"
  local destino="$BACKUP_DIR/diario/$nome"
  log "iniciando dump em $destino"
  if ! pg_dump --no-owner --no-privileges | gzip -9 > "$destino.tmp"; then
    rm -f "$destino.tmp"
    log "ERRO: pg_dump falhou"
    return 1
  fi
  gzip -t "$destino.tmp"
  mv "$destino.tmp" "$destino"
  log "dump concluído ($(du -h "$destino" | cut -f1))"

  # domingo (7) => cópia semanal
  if [ "$(date +%u)" = "7" ]; then
    cp "$destino" "$BACKUP_DIR/semanal/$nome"
    log "cópia semanal criada"
  fi
  aplicar_retencao "$BACKUP_DIR/diario" "$RETENCAO_DIARIOS"
  aplicar_retencao "$BACKUP_DIR/semanal" "$RETENCAO_SEMANAIS"

  # Cópia off-site opcional (desligada por padrão): BACKUP_OFFSITE_DEST=usuario@host:/caminho
  if [ -n "${BACKUP_OFFSITE_DEST:-}" ]; then
    log "enviando cópia off-site para $BACKUP_OFFSITE_DEST"
    if command -v rsync >/dev/null 2>&1; then
      rsync -a -e "ssh -i ${BACKUP_OFFSITE_SSH_KEY:-/run/offsite_key} -o StrictHostKeyChecking=accept-new" \
        "$destino" "$BACKUP_OFFSITE_DEST/" || log "AVISO: envio off-site falhou"
    else
      log "AVISO: rsync indisponível no container; off-site ignorado"
    fi
  fi
}

segundos_ate_proxima() {
  local agora alvo
  agora=$(date +%s)
  alvo=$(date -d "today ${BACKUP_HORA}" +%s)
  [ "$alvo" -le "$agora" ] && alvo=$(date -d "tomorrow ${BACKUP_HORA}" +%s)
  echo $((alvo - agora))
}

if [ "${1:-}" = "once" ]; then
  fazer_backup
  exit $?
fi

log "agendado diariamente às ${BACKUP_HORA} (${TZ:-UTC}); retenção ${RETENCAO_DIARIOS} diários + ${RETENCAO_SEMANAIS} semanais"
while true; do
  espera=$(segundos_ate_proxima)
  log "próximo backup em ${espera}s"
  sleep "$espera"
  fazer_backup || log "backup falhou; nova tentativa na próxima janela"
  sleep 60
done

#!/usr/bin/env bash
# Backup do PostgreSQL. Executa no container "backup" (imagem postgres:16).
#   backup.sh once    -> dump pré-deploy em ${BACKUP_DIR}/pre-deploy (retenção própria) e sai
#   backup.sh diario  -> dump diário agora (+ cópia semanal) e sai
#   backup.sh         -> loop: aguarda BACKUP_HORA (HH:MM, fuso TZ) e gera um dump diário por dia
# Arquivos: ${BACKUP_DIR}/diario/agendamento-AAAAMMDD-HHMMSS.sql.gz   (último de cada um dos N dias)
#           ${BACKUP_DIR}/semanal/...   (cópia do dump de domingo; último de cada uma das N semanas)
#           ${BACKUP_DIR}/pre-deploy/... (um por deploy; só os N mais recentes; nunca afeta diário/semanal)
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-/backups}"
BACKUP_HORA="${BACKUP_HORA:-03:00}"
RETENCAO_DIARIOS="${RETENCAO_DIARIOS:-7}"
RETENCAO_SEMANAIS="${RETENCAO_SEMANAIS:-4}"
RETENCAO_PRE_DEPLOY="${RETENCAO_PRE_DEPLOY:-5}"
PGHOST="${PGHOST:-postgres}"
PGDATABASE="${PGDATABASE:-agendamento}"
PGUSER="${PGUSER:-agendamento}"
export PGHOST PGDATABASE PGUSER

log() { echo "[backup $(date '+%F %T %Z')] $*"; }

# Retenção por data: mantém o último dump de cada um dos $2 dias mais recentes de $1.
# Os nomes (agendamento-AAAAMMDD-HHMMSS.sql.gz) ordenam cronologicamente. Nunca falha por
# diretório vazio.
aplicar_retencao_por_dia() {
  local dir="$1" manter="$2" f dia dias=0 ultimo=""
  local -a arquivos=()
  shopt -s nullglob
  arquivos=("$dir"/agendamento-*.sql.gz)
  shopt -u nullglob
  local i
  for ((i = ${#arquivos[@]} - 1; i >= 0; i--)); do
    f="${arquivos[$i]}"
    dia="${f##*/agendamento-}"
    dia="${dia%%-*}"
    if [ "$dia" != "$ultimo" ]; then
      ultimo="$dia"
      dias=$((dias + 1))
      # primeiro (mais recente) dump de um dos $manter dias mais recentes: mantém
      [ "$dias" -le "$manter" ] && continue
    fi
    log "removendo backup antigo: $f"
    rm -f -- "$f"
  done
  return 0
}

# Mantém apenas os $2 arquivos mais recentes de $1 (usado nos pré-deploy).
aplicar_retencao_por_quantidade() {
  local dir="$1" manter="$2" i
  local -a arquivos=()
  shopt -s nullglob
  arquivos=("$dir"/agendamento-*.sql.gz)
  shopt -u nullglob
  for ((i = 0; i < ${#arquivos[@]} - manter; i++)); do
    log "removendo backup antigo: ${arquivos[$i]}"
    rm -f -- "${arquivos[$i]}"
  done
  return 0
}

timestamp() { echo "${BACKUP_AGORA:-$(date +%Y%m%d-%H%M%S)}"; }

# Gera o dump em $1/<nome>; imprime o caminho final em DUMP_GERADO.
gerar_dump() {
  local dir="$1" nome destino
  mkdir -p "$dir"
  nome="agendamento-$(timestamp).sql.gz"
  destino="$dir/$nome"
  log "iniciando dump em $destino"
  if ! pg_dump --no-owner --no-privileges | gzip -9 > "$destino.tmp"; then
    rm -f "$destino.tmp"
    log "ERRO: pg_dump falhou"
    return 1
  fi
  if ! gzip -t "$destino.tmp"; then
    rm -f "$destino.tmp"
    log "ERRO: dump corrompido"
    return 1
  fi
  mv "$destino.tmp" "$destino"
  DUMP_GERADO="$destino"
  log "dump concluído ($(du -h "$destino" | cut -f1))"
}

enviar_offsite() {
  local arquivo="$1"
  # Cópia off-site opcional (desligada por padrão): BACKUP_OFFSITE_DEST=usuario@host:/caminho
  [ -n "${BACKUP_OFFSITE_DEST:-}" ] || return 0
  log "enviando cópia off-site para $BACKUP_OFFSITE_DEST"
  if command -v rsync >/dev/null 2>&1; then
    rsync -a -e "ssh -i ${BACKUP_OFFSITE_SSH_KEY:-/run/offsite_key} -o StrictHostKeyChecking=accept-new" \
      "$arquivo" "$BACKUP_OFFSITE_DEST/" || log "AVISO: envio off-site falhou"
  else
    log "AVISO: rsync indisponível no container; off-site ignorado"
  fi
}

backup_diario() {
  gerar_dump "$BACKUP_DIR/diario" || return 1
  local destino="$DUMP_GERADO"
  mkdir -p "$BACKUP_DIR/semanal"
  # domingo (7) => cópia semanal; também semeia o semanal se ainda estiver vazio
  if [ "$(date +%u)" = "7" ] || ! compgen -G "$BACKUP_DIR/semanal/agendamento-*.sql.gz" >/dev/null; then
    cp "$destino" "$BACKUP_DIR/semanal/${destino##*/}"
    log "cópia semanal criada"
  fi
  aplicar_retencao_por_dia "$BACKUP_DIR/diario" "$RETENCAO_DIARIOS"
  aplicar_retencao_por_dia "$BACKUP_DIR/semanal" "$RETENCAO_SEMANAIS"
  enviar_offsite "$destino"
}

backup_pre_deploy() {
  gerar_dump "$BACKUP_DIR/pre-deploy" || return 1
  aplicar_retencao_por_quantidade "$BACKUP_DIR/pre-deploy" "$RETENCAO_PRE_DEPLOY"
}

segundos_ate_proxima() {
  local agora alvo
  agora=$(date +%s)
  alvo=$(date -d "today ${BACKUP_HORA}" +%s)
  [ "$alvo" -le "$agora" ] && alvo=$(date -d "tomorrow ${BACKUP_HORA}" +%s)
  echo $((alvo - agora))
}

principal() {
  case "${1:-}" in
    once) backup_pre_deploy; return $? ;;
    diario) backup_diario; return $? ;;
    "") ;;
    *) echo "uso: backup.sh [once|diario]" >&2; return 64 ;;
  esac
  log "agendado diariamente às ${BACKUP_HORA} (${TZ:-UTC}); retenção ${RETENCAO_DIARIOS} diários + ${RETENCAO_SEMANAIS} semanais; pré-deploy em separado (${RETENCAO_PRE_DEPLOY})"
  while true; do
    espera=$(segundos_ate_proxima)
    log "próximo backup em ${espera}s"
    sleep "$espera"
    backup_diario || log "backup falhou; nova tentativa na próxima janela"
    sleep 60
  done
}

# Permite `source` nos testes sem executar.
if [ "${BASH_SOURCE[0]}" = "$0" ]; then
  principal "$@"
fi

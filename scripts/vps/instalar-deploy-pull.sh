#!/usr/bin/env bash
# Instala (ou atualiza) o deploy pull na VPS. Idempotente; só mexe em arquivos do agendamento.
# Executar como root, a partir de um checkout do repositório:
#   GHCR_USER=<usuario> GHCR_TOKEN_FILE=/caminho/token sudo -E bash scripts/vps/instalar-deploy-pull.sh
# O token (read:packages) é copiado para /etc/agendamento/ghcr-token com permissão 600.
# Não toca em nginx, portas nem em outros projetos Docker.
set -euo pipefail

AQUI="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$AQUI/../.." && pwd)"
ROOT="${ROOT:-}"                       # prefixo (usado nos testes)
SKIP_SYSTEMCTL="${SKIP_SYSTEMCTL:-0}"  # 1 nos testes
GHCR_USER="${GHCR_USER:-}"
GHCR_TOKEN_FILE="${GHCR_TOKEN_FILE:-}"

DEPLOY_DIR="$ROOT/opt/agendamento"
ETC_DIR="$ROOT/etc/agendamento"
UNIT_DIR="$ROOT/etc/systemd/system"
LOGROTATE_DIR="$ROOT/etc/logrotate.d"
STATE_DIR="$ROOT/var/lib/agendamento-deploy"

install -d -m 755 "$DEPLOY_DIR" "$UNIT_DIR" "$LOGROTATE_DIR"
install -d -m 700 "$ETC_DIR" "$STATE_DIR"

install -m 755 "$REPO/deploy/deploy-pull.sh" "$DEPLOY_DIR/deploy-pull.sh"
install -m 644 "$REPO/docker-compose.prod.yml" "$DEPLOY_DIR/docker-compose.prod.yml"
install -d -m 755 "$DEPLOY_DIR/deploy/backup"
install -m 755 "$REPO/deploy/backup/backup.sh" "$REPO/deploy/backup/restore.sh" "$DEPLOY_DIR/deploy/backup/"
install -m 644 "$REPO/deploy/systemd/agendamento-deploy-pull.service" "$UNIT_DIR/"
install -m 644 "$REPO/deploy/systemd/agendamento-deploy-pull.timer" "$UNIT_DIR/"
install -m 644 "$REPO/deploy/logrotate/agendamento-deploy" "$LOGROTATE_DIR/agendamento-deploy"

# Configuração: criada só na primeira vez (preserva ajustes do operador).
if [ ! -f "$ETC_DIR/deploy-pull.env" ]; then
  umask 077
  cat > "$ETC_DIR/deploy-pull.env" <<CFG
GHCR_USER=${GHCR_USER}
# DEPLOY_TAG=stable
# BACKUP_OBRIGATORIO=1
CFG
elif [ -n "$GHCR_USER" ]; then
  sed -i.bak '/^GHCR_USER=/d' "$ETC_DIR/deploy-pull.env" && rm -f "$ETC_DIR/deploy-pull.env.bak"
  echo "GHCR_USER=${GHCR_USER}" >> "$ETC_DIR/deploy-pull.env"
fi
chmod 600 "$ETC_DIR/deploy-pull.env"

if [ -n "$GHCR_TOKEN_FILE" ]; then
  install -m 600 "$GHCR_TOKEN_FILE" "$ETC_DIR/ghcr-token"
elif [ ! -f "$ETC_DIR/ghcr-token" ]; then
  echo "AVISO: informe GHCR_TOKEN_FILE (token read:packages) para o login no GHCR." >&2
fi

if [ ! -f "$DEPLOY_DIR/.env" ]; then
  echo "AVISO: $DEPLOY_DIR/.env não existe; crie-o (veja docs/DEPLOY.md) antes do primeiro ciclo." >&2
fi

if [ "$SKIP_SYSTEMCTL" != "1" ]; then
  systemctl daemon-reload
  systemctl enable --now agendamento-deploy-pull.timer
fi
echo "Deploy pull instalado. Status: systemctl status agendamento-deploy-pull.timer"

#!/usr/bin/env bash
# Simulação local do deploy pull com docker/curl falsos (sem rede, sem VPS).
# Uso: bash tests/vps/test-deploy-pull.sh
set -euo pipefail

AQUI="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$AQUI/../.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

BIN="$TMP/bin"; SIM="$TMP/sim"; mkdir -p "$BIN" "$SIM" "$TMP/deploy"
touch "$TMP/deploy/.env"

# docker falso: o "registry" é SIM/remote; o que está rodando fica em SIM/running.
cat > "$BIN/docker" <<'STUB'
#!/usr/bin/env bash
case "$1" in
  login) exit 0 ;;
  pull) [ -f "$SIM/pull_fail" ] && exit 1; exit 0 ;;
  image)
    if [ "$2" = "inspect" ]; then echo "ghcr.io/test/app@$(cat "$SIM/remote")"; else :; fi ;;
  ps) echo agendamento-backup ;;
  exec) [ -f "$SIM/backup_fail" ] && exit 1; echo backup >> "$SIM/backups"; exit 0 ;;
  compose)
    echo "$*" >> "$SIM/compose.log"
    grep '^APP_IMAGE=' .env | cut -d= -f2- > "$SIM/running" ;;
esac
STUB
# curl falso: saudável salvo se a versão em execução contém "bad".
cat > "$BIN/curl" <<'STUB'
#!/usr/bin/env bash
case "$*" in
  *api.github.com*) echo incidente >> "$SIM/incidentes"; exit 0 ;;
esac
grep -q bad "$SIM/running" 2>/dev/null && exit 1
exit 0
STUB
chmod +x "$BIN/docker" "$BIN/curl"

export PATH="$BIN:$PATH" SIM
export DEPLOY_DIR="$TMP/deploy" STATE_DIR="$TMP/state" LOG_FILE="$TMP/deploy.log"
export IMAGE_REPO="ghcr.io/test/app" HEALTH_TENTATIVAS=2 HEALTH_INTERVALO=0
export GHCR_TOKEN_FILE="$TMP/nao-existe" INCIDENT_TOKEN_FILE="$TMP/token-incidente"
echo "token" > "$INCIDENT_TOKEN_FILE"

falhas=0
confere() { # descrição, esperado, obtido
  if [ "$2" = "$3" ]; then echo "ok   - $1"; else echo "FAIL - $1 (esperado '$2', obtido '$3')"; falhas=$((falhas + 1)); fi
}
rodar() { bash "$REPO/deploy/deploy-pull.sh" >/dev/null 2>&1 || true; }

echo sha256:v1 > "$SIM/remote"
rodar
confere "primeiro deploy aplica v1" "ghcr.io/test/app@sha256:v1" "$(cat "$SIM/running")"
confere "status ok" "ok" "$(sed -n 's/.*"estado":"\([a-z]*\)".*/\1/p' "$STATE_DIR/status.json")"
confere "backup feito antes do deploy" "1" "$(wc -l < "$SIM/backups" | tr -d ' ')"

rodar
confere "sem mudança não reaplica" "1" "$(grep -c 'up -d' "$SIM/compose.log")"

echo sha256:bad2 > "$SIM/remote"
rodar
confere "versão ruim volta para v1" "ghcr.io/test/app@sha256:v1" "$(cat "$SIM/running")"
confere "status rollback" "rollback" "$(sed -n 's/.*"estado":"\([a-z]*\)".*/\1/p' "$STATE_DIR/status.json")"
confere "incidente aberto" "1" "$(wc -l < "$SIM/incidentes" | tr -d ' ')"
antes="$(grep -c 'up -d' "$SIM/compose.log")"
rodar
confere "digest falho não é repetido" "$antes" "$(grep -c 'up -d' "$SIM/compose.log")"

echo sha256:v3 > "$SIM/remote"
touch "$SIM/backup_fail"
rodar
confere "backup falho aborta atualização" "ghcr.io/test/app@sha256:v1" "$(cat "$SIM/running")"
rm "$SIM/backup_fail"
rodar
confere "v3 aplicada" "ghcr.io/test/app@sha256:v3" "$(cat "$SIM/running")"
confere "APP_IMAGE no .env" "APP_IMAGE=ghcr.io/test/app@sha256:v3" "$(grep APP_IMAGE "$DEPLOY_DIR/.env")"

touch "$SIM/pull_fail"; echo sha256:v4 > "$SIM/remote"
rodar
confere "GHCR indisponível mantém v3" "ghcr.io/test/app@sha256:v3" "$(cat "$SIM/running")"
rm "$SIM/pull_fail"

# Instalador: idempotente e restrito ao prefixo
export ROOT="$TMP/root" SKIP_SYSTEMCTL=1 GHCR_USER=usuario
echo tok > "$TMP/tok"; export GHCR_TOKEN_FILE="$TMP/tok"
bash "$REPO/scripts/vps/instalar-deploy-pull.sh" >/dev/null 2>&1
bash "$REPO/scripts/vps/instalar-deploy-pull.sh" >/dev/null 2>&1
confere "instalador cria script" "yes" "$([ -x "$ROOT/opt/agendamento/deploy-pull.sh" ] && echo yes || echo no)"
confere "token com permissão 600" "600" "$(stat -c %a "$ROOT/etc/agendamento/ghcr-token" 2>/dev/null || stat -f %Lp "$ROOT/etc/agendamento/ghcr-token")"
confere "GHCR_USER sem duplicar" "1" "$(grep -c '^GHCR_USER=' "$ROOT/etc/agendamento/deploy-pull.env")"

if [ "$falhas" -ne 0 ]; then echo "$falhas falha(s)"; exit 1; fi
echo "Todos os testes passaram"

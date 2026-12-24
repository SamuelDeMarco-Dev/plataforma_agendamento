#!/usr/bin/env bash
# Testa deploy/backup/backup.sh com pg_dump falso: exit code do modo "once", retenção por dia,
# semanal e a simulação de 10 ciclos de deploy sem apagar o backup diário.
# Uso: bash tests/vps/test-backup.sh
set -euo pipefail

AQUI="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$AQUI/../.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

BIN="$TMP/bin"; mkdir -p "$BIN"
cat > "$BIN/pg_dump" <<'STUB'
#!/usr/bin/env bash
[ -f "$SIM_PG_FALHA" ] && exit 1
echo "CREATE TABLE t();"
STUB
chmod +x "$BIN/pg_dump"
export PATH="$BIN:$PATH" SIM_PG_FALHA="$TMP/pg_falha"
export BACKUP_DIR="$TMP/backups"
SCRIPT="$REPO/deploy/backup/backup.sh"

falhas=0
confere() {
  if [ "$2" = "$3" ]; then echo "ok   - $1"; else echo "FAIL - $1 (esperado '$2', obtido '$3')"; falhas=$((falhas + 1)); fi
}
contar() { find "$1" -name 'agendamento-*.sql.gz' 2>/dev/null | wc -l | tr -d ' '; }

# 7 dias de backups diários "reais" (03:00 de cada dia) + 1 dia a mais
mkdir -p "$BACKUP_DIR/diario"
for d in 10 11 12 13 14 15 16 17; do
  echo dump | gzip > "$BACKUP_DIR/diario/agendamento-202612$d-030000.sql.gz"
done

# Bug 1: "once" deve retornar 0 mesmo com semanal/pre-deploy vazios
rc=0; BACKUP_AGORA=20261218-100000 bash "$SCRIPT" once >/dev/null 2>&1 || rc=$?
confere "once retorna 0" "0" "$rc"
confere "once grava em pre-deploy" "1" "$(contar "$BACKUP_DIR/pre-deploy")"
confere "once não toca no diário" "8" "$(contar "$BACKUP_DIR/diario")"

# Bug 2: 10 ciclos de deploy não apagam o backup diário
for i in 1 2 3 4 5 6 7 8 9 10; do
  BACKUP_AGORA="20261218-1100$(printf '%02d' "$i")" bash "$SCRIPT" once >/dev/null 2>&1
done
confere "10 deploys: diário intacto" "8" "$(contar "$BACKUP_DIR/diario")"
confere "10 deploys: pre-deploy limitado a 5" "5" "$(contar "$BACKUP_DIR/pre-deploy")"
confere "pre-deploy mantém os mais recentes" "agendamento-20261218-110010.sql.gz" \
  "$(find "$BACKUP_DIR/pre-deploy" -name '*.sql.gz' -exec basename {} \; | sort | tail -n 1)"

# once falha de verdade quando o pg_dump falha
touch "$SIM_PG_FALHA"
rc=0; BACKUP_AGORA=20261218-120000 bash "$SCRIPT" once >/dev/null 2>&1 || rc=$?
confere "once retorna erro se pg_dump falha" "1" "$rc"
rm "$SIM_PG_FALHA"
confere "dump parcial não fica" "0" "$(find "$BACKUP_DIR" -name '*.tmp' | wc -l | tr -d ' ')"

# Retenção diária por data: vários dumps no mesmo dia contam como um dia só
for h in 100000 110000 120000; do
  echo dump | gzip > "$BACKUP_DIR/diario/agendamento-20261217-$h.sql.gz"
done
BACKUP_AGORA=20261218-030000 bash "$SCRIPT" diario >/dev/null 2>&1
dias="$(find "$BACKUP_DIR/diario" -name '*.sql.gz' | sed 's/.*agendamento-\([0-9]*\)-.*/\1/' | sort -u | wc -l | tr -d ' ')"
confere "diário mantém 7 dias distintos" "7" "$dias"
confere "diário mantém o último do dia 17" "1" "$(find "$BACKUP_DIR/diario" -name 'agendamento-20261217-*' | wc -l | tr -d ' ')"
confere "diário mantém 20261217-120000" "yes" "$([ -f "$BACKUP_DIR/diario/agendamento-20261217-120000.sql.gz" ] && echo yes || echo no)"
confere "diário descartou dia mais antigo" "no" "$([ -f "$BACKUP_DIR/diario/agendamento-20261210-030000.sql.gz" ] && echo yes || echo no)"
confere "semanal semeado (não vazio)" "1" "$(contar "$BACKUP_DIR/semanal")"

# Semanal: retenção das últimas 4
for d in 01 08 15 22 29; do
  echo dump | gzip > "$BACKUP_DIR/semanal/agendamento-202611$d-030000.sql.gz" 2>/dev/null || true
done
BACKUP_AGORA=20261219-030000 bash "$SCRIPT" diario >/dev/null 2>&1
confere "semanal mantém no máximo 4" "4" "$(contar "$BACKUP_DIR/semanal")"

if [ "$falhas" -ne 0 ]; then echo "$falhas falha(s)"; exit 1; fi
echo "Todos os testes passaram"

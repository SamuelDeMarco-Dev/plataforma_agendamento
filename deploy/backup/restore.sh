#!/usr/bin/env bash
# Restaura um dump .sql.gz gerado por backup.sh.
# Uso (na pasta do compose):
#   restore.sh <arquivo.sql.gz> [banco-destino]
# Por segurança restaura em um banco NOVO ("agendamento_restore" por padrão) e nunca
# sobrescreve o banco em uso. Para trocar o banco de produção, siga docs/DEPLOY.md.
set -euo pipefail

ARQUIVO="${1:?uso: restore.sh <arquivo.sql.gz> [banco-destino]}"
DESTINO="${2:-agendamento_restore}"
PGHOST="${PGHOST:-postgres}"
PGUSER="${PGUSER:-agendamento}"
PRINCIPAL="${PGDATABASE:-agendamento}"
export PGHOST PGUSER

[ -f "$ARQUIVO" ] || { echo "arquivo não encontrado: $ARQUIVO" >&2; exit 1; }
if [ "$DESTINO" = "$PRINCIPAL" ]; then
  echo "recusado: o banco de destino não pode ser o banco em uso ($PRINCIPAL)" >&2
  exit 1
fi
gzip -t "$ARQUIVO"

if psql -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname='${DESTINO}'" | grep -q 1; then
  echo "recusado: o banco ${DESTINO} já existe; remova-o manualmente ou escolha outro nome" >&2
  exit 1
fi
createdb "$DESTINO"
gunzip -c "$ARQUIVO" | psql -v ON_ERROR_STOP=1 -q -d "$DESTINO"
echo "restaurado em ${DESTINO}: $(psql -d "$DESTINO" -tAc "SELECT count(*) FROM information_schema.tables WHERE table_schema='public'") tabelas"

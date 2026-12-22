#!/usr/bin/env bash
# Executado na VPS pelo workflow de deploy. Espera em /opt/agendamento:
#   docker-compose.prod.yml e .env (gerado pelo workflow a partir dos GitHub Secrets).
# Uso: remote-deploy.sh <imagem>   (token do GHCR em GHCR_TOKEN/GHCR_USER)
set -euo pipefail
cd /opt/agendamento

IMAGE="$1"
sed -i '/^APP_IMAGE=/d' .env
echo "APP_IMAGE=${IMAGE}" >> .env

echo "$GHCR_TOKEN" | docker login ghcr.io -u "$GHCR_USER" --password-stdin >/dev/null
docker compose -p agendamento -f docker-compose.prod.yml pull app
docker compose -p agendamento -f docker-compose.prod.yml up -d --no-build --remove-orphans
# Garante o serviço de backup (não recria volumes; postgres-data e postgres-backups são preservados)
docker compose -p agendamento -f docker-compose.prod.yml up -d --no-build backup
docker logout ghcr.io >/dev/null

# Aguarda o healthcheck do container da aplicação
for i in $(seq 1 30); do
  status=$(docker inspect -f '{{.State.Health.Status}}' agendamento-app 2>/dev/null || echo starting)
  if [ "$status" = "healthy" ]; then
    echo "Aplicação saudável (${IMAGE})"
    docker image prune -f >/dev/null
    exit 0
  fi
  sleep 5
done
echo "Aplicação não ficou saudável a tempo" >&2
docker logs --tail 100 agendamento-app >&2
exit 1

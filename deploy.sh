#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
command -v docker >/dev/null || { echo 'Install and start Docker Desktop first.'; exit 1; }
docker compose version
docker info >/dev/null
[[ -f .env ]] || bash init-env.sh
bash init-tls.sh
docker compose config --quiet
docker compose up --build -d
# Check readiness using the actual HTTPS endpoint, without bypassing certificate validation.
if command -v curl >/dev/null; then
  for ((i=0;i<60;i++)); do
    if curl --silent --fail --max-time 3 --cacert tls/ca.crt https://localhost:8443/api/csrf >/dev/null; then
      echo 'Ready: https://localhost:8443'; exit 0
    fi
    sleep 3
  done
  echo 'Backend not ready. Check docker compose ps and docker compose logs --tail=100 back front.'
  exit 1
fi
docker compose ps
echo 'Open https://localhost:8443 after importing tls/ca.crt into your trust store.'

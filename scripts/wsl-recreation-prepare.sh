#!/usr/bin/env bash
# Prepare a local-only Compose overlay for the Swofty HypixelRecreation test server in WSL.
# Never writes secrets to the repo; .env stays inside the WSL test-server checkout.
set -euo pipefail
cd "$HOME/skyagent-test/HypixelRecreation"
if [ ! -f .env ]; then
  umask 077
  secret="$(head -c 48 /dev/urandom | base64 | tr -d '/+=' | cut -c1-40)"
  printf 'FORWARDING_SECRET=%s\n' "$secret" > .env
  chmod 600 .env
  echo "Created local .env (secret not displayed)"
fi
cat > docker-compose.local.yml <<'EOF'
# SkyAgent local test override: loopback-only published ports, private databases.
services:
  mongodb:
    ports: !reset []
  redis:
    ports: !reset []
  proxy:
    ports: !override
      - "127.0.0.1:25565:25565"
  pack_server:
    ports: !override
      - "127.0.0.1:7270:7270"
EOF
docker compose -f docker-compose.yml -f docker-compose.local.yml config --quiet
echo "Compose config OK"
docker compose -f docker-compose.yml -f docker-compose.local.yml config --format json | python3 -c 'import json,sys; d=json.load(sys.stdin); print("services:", ",".join(sorted(d["services"]))); print("published:", {n:s.get("ports",[]) for n,s in d["services"].items() if s.get("ports")})'

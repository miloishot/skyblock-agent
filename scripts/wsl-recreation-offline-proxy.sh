#!/usr/bin/env bash
# Local private test server only: offline dev clients (Loom dev user) cannot authenticate to an online-mode proxy.
set -euo pipefail
cd "$HOME/skyagent-test/HypixelRecreation"
sed -i 's/^online-mode = true/online-mode = false/' configuration/velocity.toml
grep -n '^online-mode' configuration/velocity.toml
docker compose -f docker-compose.yml -f docker-compose.local.yml build proxy
docker compose -f docker-compose.yml -f docker-compose.local.yml up -d --force-recreate --wait --wait-timeout 180 proxy
docker compose -f docker-compose.yml -f docker-compose.local.yml ps --format 'table {{.Name}}\t{{.Status}}\t{{.Ports}}' | grep -E 'NAME|proxy'

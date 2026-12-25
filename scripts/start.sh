#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
echo "Starting TradeX local infrastructure via Docker Compose..."
docker compose -f "$ROOT_DIR/infrastructure/docker-compose.yml" up -d
echo "TradeX services requested:"
echo "  Frontend : http://localhost:3001"
echo "  Backend  : http://localhost:8081"
echo "  Swagger  : http://localhost:8081/swagger-ui.html"
echo "  Postgres : localhost:5434"
echo "  Redis    : localhost:6380"

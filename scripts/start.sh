#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="$ROOT_DIR/.env"
COMPOSE_FILE="$ROOT_DIR/infrastructure/docker-compose.yml"

if command -v docker >/dev/null 2>&1; then
  DOCKER_BIN="docker"
elif [ -x "/Applications/Docker.app/Contents/Resources/bin/docker" ]; then
  DOCKER_BIN="/Applications/Docker.app/Contents/Resources/bin/docker"
else
  echo "Error: docker CLI not found." >&2
  exit 1
fi

COMPOSE_ARGS=(-f "$COMPOSE_FILE")
if [ -f "$ENV_FILE" ]; then
  COMPOSE_ARGS=(--env-file "$ENV_FILE" -f "$COMPOSE_FILE")
fi

echo "Starting TradeX local infrastructure via Docker Compose..."
"$DOCKER_BIN" compose "${COMPOSE_ARGS[@]}" up -d --build
echo "TradeX services requested:"
echo "  Frontend : http://localhost:3001"
echo "  Backend  : http://localhost:8081"
echo "  Swagger  : http://localhost:8081/swagger-ui.html"
echo "  Postgres : localhost:5435 (container 5432)"
echo "  Redis    : localhost:6381 (container 6379)"

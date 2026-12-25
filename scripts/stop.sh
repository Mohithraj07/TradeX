#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
echo "Stopping TradeX services..."
docker compose -f "$ROOT_DIR/infrastructure/docker-compose.yml" down
echo "TradeX services stopped."

# TradeX v1.0.7 — Deployment & Operations Guide

## Port Allocation (SafeRoute-Safe)
| Service | Host Port | Container Port |
|---|---:|---:|
| PostgreSQL 16 | `5435` | `5432` |
| Redis 7 | `6381` | `6379` |
| Backend (Spring Boot 3.4.3) | `8081` | `8081` |
| Frontend (Nginx + React 19) | `3001` | `80` |

## Start / Stop
```bash
cp .env.example .env
./scripts/start.sh   # uses --env-file .env -f infrastructure/docker-compose.yml
./scripts/stop.sh    # stops containers, preserves volumes
```

## Health & Docs
- Frontend: `http://localhost:3001`
- Backend health: `http://localhost:8081/actuator/health`
- Swagger UI: `http://localhost:8081/swagger-ui/index.html`

Never run `docker compose down -v` or `docker system prune` if you wish to preserve trading history.

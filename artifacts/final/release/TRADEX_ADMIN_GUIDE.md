# TradeX v1.0.7 — Admin & Operations Guide

## Local Deployment (Docker Compose)
```bash
cp .env.example .env
./scripts/start.sh   # --env-file .env -f infrastructure/docker-compose.yml up -d --build
./scripts/stop.sh    # down (preserves volumes)
```

## Ports (Isolated from Women’s SafeRoute)
- Frontend (Nginx): `http://localhost:3001` (container `80`)
- Backend (Spring Boot 3.4.3): `http://localhost:8081` (container `8081`)
- Swagger / OpenAPI: `http://localhost:8081/swagger-ui.html`
- PostgreSQL 16: `localhost:5435` (container `5432`)
- Redis 7: `localhost:6381` (container `6379`)

## Health & Monitoring
- Backend health: `curl http://localhost:8081/actuator/health`
- Logs: `docker logs --tail 100 tradex-backend`
- Database migrations: Managed automatically at startup by Flyway (`V1__initial_schema.sql`, `V2__seed_reference_data.sql`).

## Production Hardening Checklist
Before any non-local deployment:
1. Set a unique ≥32-char `TRADEX_JWT_SECRET`.
2. Change `POSTGRES_PASSWORD`.
3. Restrict `TRADEX_CORS_ALLOWED_ORIGINS` to your exact HTTPS domain.
4. Enable TLS termination in front of Nginx.

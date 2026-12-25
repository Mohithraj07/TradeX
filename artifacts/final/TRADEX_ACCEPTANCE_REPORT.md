# TradeX — Phase 3 Full Runtime & Acceptance Report

**Date**: 2026-12-25  
**Project**: `/Users/mohithrajs/Documents/TradeX`  
**Status Legend**: `PASS` | `FAIL` | `BLOCKED` | `NOT TESTED`

---

## 1. Priority-by-Priority Results

| Priority | Check | Status | Actual Evidence |
|---|---|---|---|
| **P1 — Docker & Runtime** | Docker daemon connectivity | `PASS` | Docker Engine `29.10.2` verified via `/Applications/Docker.app/Contents/Resources/bin/docker info` (sandbox blocks `~/.docker/config.json`; unsandboxed CLI works without modifying config) |
| **P1 — Docker & Runtime** | `docker-compose.yml` validity | `PASS` | `docker compose config --quiet` exited `0` (`DOCKER_COMPOSE_YAML=OK`) |
| **P1 — Docker & Runtime** | Full Compose stack start on default ports | `BLOCKED` | Ports `5434` and `6380` are currently occupied on the host by another running project (`womens-saferoute-postgres-1` and `womens-saferoute-redis-1`). Those containers were left untouched. To run TradeX simultaneously, set `POSTGRES_PORT=5435` and `REDIS_PORT=6381` in `.env` |
| **P1 — Flyway & Persistence** | Fresh PostgreSQL container Flyway run | `NOT TESTED` | Deferred to avoid colliding with existing `5434`/`6380` host containers |
| **P2 — Persistent Simulations** | PostgreSQL entities & repositories (`simulation_sessions`, `simulation_orders`) | `PASS` | Replaced `ConcurrentHashMap` in `SimulationController` with JPA entities & repositories (`GET`, `POST`, `GET /{id}`, `POST /{id}/step`, `POST /{id}/orders`, `DELETE /{id}`) |
| **P2 — Persistent Simulations** | Ownership & look-ahead bias prevention | `PASS` | `simulationSessionsPersistAndEnforceOwnership` verified; candles sliced to `currentBarIndex` |
| **P3 — Frontend Tests** | Vitest + RTL + jest-dom + user-event + jsdom | `PASS` | **9/9 tests passed in 190 ms** (`src/test/TradeX.test.tsx`) |
| **P3 — Frontend Build** | TypeScript + Vite production bundle | `PASS` | `tsc -b && vite build` exited `0` in 849 ms |
| **P4 — Browser Acceptance** | Live end-to-end Playwright/browser session | `NOT TESTED` | Not executed in this session (requires free backend/DB ports or overriding `.env` ports) |
| **P5 — Security** | API rate limiting (`RateLimitFilter`) | `PASS` | Zero-dependency sliding-window limiter added (`30/min` auth, `120/min` POST orders); verified HTTP `429` via `rateLimiterBlocksExcessiveAuthRequestsWith429` |
| **P5 — Security** | Multi-user isolation & IDOR fixes | `PASS` | Orders, watchlists (`removeItem`), simulations, and refresh-token rotation all tested and passing |
| **P6 — Market Data** | Coinbase public spot API (live host) | `PASS` | Returned `{"data":{"amount":"49932.73","base":"BTC","currency":"USD"}}` |
| **P6 — Market Data** | Frankfurter ECB FX API (live host) | `PASS` (Fixed!) | Caught `301 Moved Permanently` from `api.frankfurter.app` -> updated default URL to `https://api.frankfurter.dev/v1`, verified live response `{"amount":1.0,"base":"USD","date":"2026-12-24","rates":{"INR":92.89}}` |
| **P6 — Market Data** | Simulated label integrity | `PASS` | Verified `freshnessBadgeClass('SIMULATED') !== freshnessBadgeClass('LIVE')`; NSE/BSE/NASDAQ/NYSE remain explicitly `SIMULATED` |

---

## 2. Automated Test Totals

- **Backend Integration Suite** (`mvn -o test`): **`13/13 PASS`** (0 failures, 0 errors, Spring Boot 3.4.3, Java 21, 23 JPA repositories)
  - Includes persistent `SimulationSession` / `SimulationOrder` ownership test
  - Includes `RateLimitFilter` HTTP `429` abuse-protection test
  - Includes full double-entry ledger balance check across all groups
- **Frontend Test Suite** (`npm test`): **`9/9 PASS`** (190 ms, Vitest 3.2.7 + React Testing Library + jsdom)
- **Frontend Production Build** (`npm run build`): **`PASS`** (849 ms, 0 TypeScript errors)

---

## 3. Running TradeX Safely Alongside Existing Containers

Because `5434` and `6380` are already in use by `womens-saferoute` on this machine, override those two ports in `.env` before starting TradeX:

```bash
cp .env.example .env
# In .env, set:
#   POSTGRES_PORT=5435
#   REDIS_PORT=6381
#   SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5435/tradex
#   REDIS_PORT=6381
./scripts/start.sh
```

Stop TradeX with:
```bash
./scripts/stop.sh
```

*(Never touches `womens-saferoute` or any other Docker project.)*

---

## 4. Honest Readiness Verdict

TradeX is **ready for local educational development and paper trading** once started on non-conflicting ports (`5435`/`6381` in `.env`). Before claiming full browser-verified acceptance, execute one live Compose startup on free ports and run a quick browser click-through of registration, BUY/SELL execution, holdings, and replay persistence across restart.

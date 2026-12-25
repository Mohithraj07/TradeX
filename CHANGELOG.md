# Changelog

## 1.0.7 — 2026-12-25 (Final Closure & Session Reliability)
- **Session Reliability**: Added single-flight automatic JWT refresh (`inFlightRefresh`) in `frontend/src/services/api.ts` with one-time request retry and safe logout/redirect to `/login` on refresh failure (no infinite loops, no refresh-rotation races).
- **Dashboard Honesty**: Replaced fabricated `₹0.00` fallback balances on API failure with `—` / `Unavailable` and an explicit error banner.
- **Accessibility**: Added `label`, `id="terminal-symbol-search"`, `name="symbolSearch"`, `type="search"`, and `autoComplete="off"` to Trading Terminal search input (verified **0 console messages / 0 warnings** in Chrome).
- **Verification**: Backend **`15/15 PASS`**, Frontend **`14/14 PASS`**, Vite build **`PASS`**, Chrome Dashboard & Trading Terminal **`PASS`**. Created `artifacts/final/TRADEX_FINAL_CLOSURE_REPORT.md`.

## 1.0.6 — 2026-12-25 (Final Deep Audit & Hardening)
- **Market Data**: Reclassified Frankfurter/ECB FX rates from `LIVE` → `DAILY_REFERENCE`; added safe live-price baseline anchoring for Coinbase crypto quotes to eliminate fake % changes against static seed prices.
- **UX & Accessibility**: Replaced raw Markdown `<pre>` in `LearningPage` with a safe, zero-dependency React Markdown renderer; added `crypto.randomUUID()` `idempotencyKey` on order submits; added `id`/`name`/`htmlFor`/`autoComplete` across `RegisterPage`, `TradingTerminalPage`, `RiskCalculatorPage`, and `SettingsPage`.
- **Verification**: Backend **`15/15 PASS`** (added `doubleCancelCannotReleaseReservedFundsTwice` and `portfolioEquityReconcilesAcrossMultipleBuysAndSells`), Frontend **`10/10 PASS`** (added `DAILY_REFERENCE` & Markdown tests), Vite build `PASS`, SQL ledger reconciliation **`0` unbalanced groups**, DB persistence across container restart verified, real Chrome post-rebuild regression **`PASS`**. Created `artifacts/final/TRADEX_FINAL_DEEP_AUDIT_REPORT.md`.

## 1.0.5 — 2026-12-25 (Real Chrome Browser Acceptance & P0 PostgreSQL Fix)
- **P0 Fix**: Fixed HTTP `500` on `GET /api/v1/instruments` in PostgreSQL (`ERROR: function upper(bytea) does not exist`) by replacing untyped nullable JPQL `UPPER(:param)` with null-safe Java filtering in `InstrumentController`.
- **FX Live Refresh**: Added `@PostConstruct` + `@Scheduled` to `CurrencyConversionService.refreshUsdInrFromFrankfurter()` (verified live `USD/INR: 92.89` from `FRANKFURTER_ECB`).
- **UI/UX Fixes**: Fixed truncated CRYPTO session label (`24/7 UTC`), empty `Est. Value ()` parens, `"Completed ✓"` state on Learning Centre, accessible form labels/`autoComplete` on LoginPage, and added a responsive mobile navigation drawer (`390x844`).
- **Verification**: Full Chrome E2E acceptance test **PASS** (0 console errors, 0 HTTP 4xx/5xx across 44 retest requests); verified `MARKET BUY`, `MARKET SELL`, `LIMIT BUY`, `Cancel`, Holdings P&L, Dashboard Gainers/Losers, Markets, Watchlists, Heatmap, Risk Calculator, Replay Simulator, and mobile drawer.

## 1.0.4 — 2026-12-25 (Live Stack API & Security Verification)
- Verified **22/22 live PostgreSQL-backed API, financial ledger, and multi-user isolation checks** against running TradeX Docker stack (`localhost:8081`).
- Confirmed live `COINBASE_PUBLIC_SPOT` `BTC` price feed (`LIVE`) and honest `SIMULATED` equity labels.
- Identified minor gap: `CurrencyConversionService.refreshUsdInrFromFrankfurter()` needs a `@Scheduled`/`@PostConstruct` trigger to automatically refresh `USD/INR` from `SIMULATED_BASELINE`.
- Documented Chrome remote debugging blocker and full results in `artifacts/final/TRADEX_BROWSER_ACCEPTANCE_REPORT.md`.

## 1.0.3 — 2026-12-25 (Docker Port Conflict Fix & Full Stack Verification)
- **Port Remapping**: Updated PostgreSQL host port from `5434` → `5435` (`5435:5432`) and Redis host port from `6380` → `6381` (`6381:6379`) across `infrastructure/docker-compose.yml`, `.env`, `.env.example`, `backend/src/main/resources/application.yml`, `scripts/start.sh`, `scripts/stop.sh`, and `README.md`.
- **Reliable Env Loading**: Updated `scripts/start.sh` and `scripts/stop.sh` to explicitly pass `--env-file "$ROOT_DIR/.env" -f "$COMPOSE_FILE"` and auto-detect `/Applications/Docker.app/Contents/Resources/bin/docker`.
- **Live Verification**: Started all 4 TradeX containers alongside untouched `womens-saferoute` containers. Verified Flyway `v1` + `v2` migrations on fresh PostgreSQL 16.16, Hibernate `validate` pass, `32` instruments bootstrapped, `/actuator/health` → `{"status":"UP"}`, frontend `http://localhost:3001` → HTTP `200`, and Swagger `http://localhost:8081/swagger-ui/index.html` → HTTP `200`.

## 1.0.2 — 2026-12-25 (Phase 3 Runtime & Acceptance Hardening)
- **Persistent Simulation Engine**: Added `SimulationSession` and `SimulationOrder` JPA entities and repositories; replaced in-memory `ConcurrentHashMap` in `SimulationController` with full PostgreSQL CRUD (`GET`, `POST`, `GET /{id}`, `POST /{id}/step`, `POST /{id}/orders`, `DELETE /{id}`) and strict user ownership checks.
- **Security**: Added zero-dependency sliding-window `RateLimitFilter` protecting `/api/v1/auth/login`, `/api/v1/auth/register`, and `POST /api/v1/orders` with HTTP `429`.
- **Frontend Tests**: Added Vitest + React Testing Library + `@testing-library/jest-dom` + `@testing-library/user-event` + `jsdom` with 9 behavioral tests (`src/test/TradeX.test.tsx`) and Node 26 `localStorage` test shim.
- **Market Data Fix**: Detected `301` redirect from `api.frankfurter.app` during live connectivity test and updated default FX base URL to `https://api.frankfurter.dev/v1` (verified live ECB `USD/INR`).
- **Verification**: Backend `13/13 PASS`, Frontend `9/9 PASS`, Vite build `PASS`, Docker Compose YAML valid (`29.10.2`), Coinbase & Frankfurter live host connectivity `PASS`. Created `artifacts/final/TRADEX_ACCEPTANCE_REPORT.md`.

## 1.0.1 — 2026-12-25 (Comprehensive Audit Fixes)
- **Security**: Fixed IDOR in `WatchlistController.removeItem` (now verifies `item.watchlistId` matches owned watchlist); added JSON `401 Unauthorized` entry point; clamped ledger pagination `size` to `[1, 200]`.
- **Financial Integrity**: Fixed `AccountService.resetAccount` to cancel pending orders and write off active holdings via balanced `ACCOUNT_RESET_HOLDING` ledger entries; fixed `ExecutionEngineService.modifyOrder` to recalculate and lock `reservedBalance`; added 2 bps slippage reservation buffer on `BUY MARKET`; split `SELL` ledger entries into `TRADE_SELL_COST`, `TRADE_SELL_GAIN`/`LOSS`, and `TRADE_CHARGES`; validated `GTT` limit price.
- **Validation**: Hardened numeric validation in `RiskController` and side validation in `SimulationController`; surfaced `requestedTimeframe` metadata in `MarketController`.
- **Testing & Docs**: Expanded backend integration tests from 6 to **11/11 passing**; created `artifacts/final/TRADEX_AUDIT_REPORT.md`.

## 1.0.0 — 2026-12-25
- Initial greenfield release of **TradeX** (Multi-User, Multi-Market Paper Trading & Financial Learning Platform).
- Added Spring Boot 3.4.3 modular monolith backend (`com.tradex`), Flyway migrations (`V1`, `V2`), double-entry ledger, multi-market execution engine, Coinbase/Frankfurter free adapters, WebSocket quote broadcast, and OpenAPI/Swagger documentation.
- Added React 19 + TypeScript + Vite + Tailwind CSS + TradingView Lightweight Charts frontend with 16 interactive screens and permanent `PAPER MODE` indicator.
- Added Docker Compose infrastructure (PostgreSQL 16, Redis 7, backend, frontend).
- Added Spring Boot integration test suite verifying accounting integrity, idempotency, reservations, and multi-user tenant isolation.

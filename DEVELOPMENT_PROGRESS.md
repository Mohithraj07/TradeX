# TradeX Development Progress

## Completed Phases

- **Phase 0 — Architecture & Foundation**: Greenfield directory layout, Docker Compose (Postgres 16, Redis 7, Spring Boot backend, Nginx frontend), `.env.example`, `.gitignore`, startup/shutdown scripts.
- **Phase 1 — Auth, Accounts & Ledger**: Multi-user registration/login/logout/refresh JWT, BCrypt hashing, independent ₹50,00,000 configurable paper accounts, immutable double-entry ledger (`BigDecimal`).
- **Phase 2 — Market Data & Instruments**: 32 seeded instruments across NSE, BSE, NASDAQ, NYSE, Crypto + indices, Coinbase free public spot adapter, Frankfurter free FX adapter, timezone-aware market sessions, simulated fallback engine, WebSocket broadcast `/topic/market/quotes`.
- **Phase 3 — Dashboard, Watchlists & Heatmap**: Executive KPI dashboard, gainers/losers, global session clocks, private custom watchlists, interactive market heatmap.
- **Phase 4 — Charts & Technical Analysis**: TradingView Lightweight Charts candlesticks with backend-computed SMA20, EMA12, EMA26, RSI14, MACD, Bollinger Bands.
- **Phase 5 — Orders & Execution Engine**: MARKET, LIMIT, STOP_LOSS, STOP_LIMIT orders, pessimistic account locking, idempotency keys, fund & quantity reservation, configurable charge engine, slippage simulation, modification & cancellation with automatic reservation release, scheduled limit/stop matcher.
- **Phase 6 — Portfolio & Multi-Currency Accounting**: Holdings valuation preserving original currency and FX rates, realized/unrealized P&L in INR.
- **Phase 7 — Replay Simulator & Performance Coach**: Bar-by-bar historical replay (no look-ahead bias), local rule-based Performance Coach, trading analytics.
- **Phase 8 — Research & Economic Calendar**: News feed placeholder with attribution/notice and economic calendar with honest `UNAVAILABLE` tags for unverified figures.
- **Phase 9 — Journal, Risk Calculator & Learning Centre**: Private trading journal CRUD, exact `BigDecimal` risk/position-sizing calculator, 6 original learning modules with progress tracking.
- **Phase 10 — Verification & Docs**: Spring Boot integration test suite passing (`6/6`), architecture/API/security/market-data documentation.

## Test Results

- Backend (`mvn -o test`): **13 passed, 0 failed, 0 errors** (Spring Boot 3.4.3, Java 21, 23 JPA repositories, H2 PostgreSQL mode).
  - Registration & ₹50,00,000 default paper account + balanced ledger
  - Market BUY/SELL + idempotency + holdings + cash updates
  - Limit order reservation + cancellation release
  - Multi-user isolation (cross-user order access rejected)
  - Insufficient funds rejection
  - Account reset confirmation, audit preservation, holding write-off & open order cancellation
  - `modifyOrder` reservation adjustment & insufficient-funds rejection
  - Sell without holding rejected & **every** double-entry ledger group balanced
  - Refresh-token rotation revokes previous token
  - Watchlist item ownership enforcement
  - Persistent `SimulationSession` / `SimulationOrder` DB storage & ownership isolation
  - `RateLimitFilter` HTTP `429` auth abuse protection
- Frontend (`npm test`): **9 passed, 0 failed** (Vitest 3.2.7 + React Testing Library + jsdom).
- Frontend build (`npm run build`): **PASS** (`tsc -b && vite build`, 849 ms).
- Live provider checks: Coinbase public spot (`PASS`), Frankfurter `api.frankfurter.dev/v1` (`PASS`, updated from `301` redirect).
- Docker Compose live stack (`./scripts/start.sh`): **PASS** — PostgreSQL `5435:5432` (healthy, Flyway v2 applied), Redis `6381:6379` (healthy), Backend `8081:8081` (`{"status":"UP"}`, Swagger HTTP `200`), Frontend `3001:80` (HTTP `200`). Existing `womens-saferoute` containers untouched.
- Live PostgreSQL-backed API, ledger & multi-user isolation suite: **22/22 PASS** (including live Coinbase `BTC` quote and `SIMULATED` equity verification).
- Chrome real-browser acceptance: **PASS** — P0 `GET /api/v1/instruments` PostgreSQL `bytea` 500 error caught, fixed, rebuilt, and retested. Full `MARKET BUY` → `MARKET SELL` → `LIMIT BUY` → `CANCEL`, Holdings P&L, Dashboard Gainers/Losers, Markets, Watchlists, Heatmap, Risk Calculator, Replay Simulator, and mobile drawer verified with **0 console errors / 0 HTTP 4xx/5xx across 44 requests**.
- Live FX refresh verified: `USD/INR = 92.89` (`FRANKFURTER_ECB`, `LIVE`).
- **Final Deep Audit (v1.0.6)**: Backend **`15/15 PASS`**, Frontend **`10/10 PASS`**, Vite build **`PASS`**, SQL ledger reconciliation **`0` unbalanced groups** across 32 entries, `USD/INR` classified **`DAILY_REFERENCE`**, crypto baseline safely anchored, Learning Centre Markdown formatted cleanly, DB persistence across container rebuild verified (`4 users`, `6 orders`, `2 holdings`, `32 ledger_entries`, `2 sim_sessions`), SafeRoute untouched.
- **Final Closure (v1.0.7 — COMPLETE)**: Added single-flight JWT refresh + single retry + safe `/login` redirect, removed fabricated `₹0.00` fallback on Dashboard error, fixed Trading Terminal search accessibility (`<no console messages found>` in Chrome). Backend **`15/15 PASS`**, Frontend **`14/14 PASS`**, Vite build **`PASS`**.
- Reports: [TRADEX_AUDIT_REPORT.md](artifacts/final/TRADEX_AUDIT_REPORT.md), [TRADEX_ACCEPTANCE_REPORT.md](artifacts/final/TRADEX_ACCEPTANCE_REPORT.md), [TRADEX_BROWSER_ACCEPTANCE_REPORT.md](artifacts/final/TRADEX_BROWSER_ACCEPTANCE_REPORT.md), [TRADEX_FINAL_DEEP_AUDIT_REPORT.md](artifacts/final/TRADEX_FINAL_DEEP_AUDIT_REPORT.md), and [TRADEX_FINAL_CLOSURE_REPORT.md](artifacts/final/TRADEX_FINAL_CLOSURE_REPORT.md).

## Known Limitations (Free-Only Constraints)

- Real-time NSE/BSE/NASDAQ/NYSE L1/L2 feeds require paid exchange licenses and are therefore run in clearly labeled `SIMULATED` mode locally.
- Economic calendar actual/forecast numbers are marked `UNAVAILABLE` unless connected to a verified free public release feed.
- Forgot-password emails are stubbed in local mode to avoid paid email/SMS gateways.

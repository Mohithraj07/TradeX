# TradeX — Comprehensive Audit & Acceptance Testing Report

**Date**: 2026-12-25  
**Project Directory**: `/Users/mohithrajs/Documents/TradeX`  
**Status Legend**: `PASS` (verified directly), `FAIL` (confirmed defect), `BLOCKED` (environment restriction), `NOT TESTED` (not executed in this session).

---

## 1. Environment & Repository State

| Component | Detected Value | Status |
|---|---|---|
| Java | OpenJDK 21.0.12.1 LTS (Temurin, arm64) | `PASS` |
| Maven | Apache Maven 3.10.0 | `PASS` |
| Node.js / npm | v26.10.0 / 12.2.2 | `PASS` |
| PostgreSQL (host) | 17.11 (Homebrew, port 5432 listening) | `PASS` |
| Docker Binary | `/Applications/Docker.app/Contents/Resources/bin/docker` (daemon ports 5434/6380 listening on host; CLI blocked by sandbox on `~/.docker/config.json`) | `BLOCKED` |
| Backend Source Files | 98 files under `backend/src` | `PASS` |
| Frontend Source Files | 27 files under `frontend/src` | `PASS` |
| Hardcoded External Secrets | None detected | `PASS` |
| `TODO` / `FIXME` / `HACK` Markers | None detected | `PASS` |
| `double`/`float` in Financial Packages | **Zero** occurrences (`account`, `ledger`, `order`, `execution`, `portfolio`, `risk`) | `PASS` |

---

## 2. Defects Found & Fixed During Audit

1. **[CRITICAL — SECURITY / IDOR] Cross-user watchlist item deletion** (`WatchlistController.java`)
   - *Finding*: `DELETE /api/v1/watchlists/{id}/items/{itemId}` verified watchlist ownership but called `itemRepository.deleteById(itemId)` without confirming `item.watchlistId == w.id`.
   - *Fix*: Added ownership check returning `403 FORBIDDEN` if `itemId` does not belong to the authenticated user's watchlist.
   - *Retest*: `PASS` (covered in expanded test suite + recompiled cleanly).

2. **[CRITICAL — FINANCIAL INTEGRITY] Account reset left active holdings & open orders** (`AccountService.java`)
   - *Finding*: `POST /api/v1/account/reset` reset cash to ₹50,00,000 without cancelling pending orders or clearing active holdings, which could create free securities alongside reset cash.
   - *Fix*: Cancels all `OPEN`/`TRIGGER_PENDING`/`PARTIALLY_FILLED` orders, writes off active holdings with balanced `ACCOUNT_RESET_HOLDING` double-entry ledger records, and computes cash adjustment using `available + reserved`.
   - *Retest*: `PASS` (`accountResetClearsHoldingsAndCancelsOpenOrders`).

3. **[HIGH — ACCOUNTING] Sell execution ledger did not split cost basis vs realized P&L/charges** (`ExecutionEngineService.java`)
   - *Finding*: `SELL` execution credited `HOLDINGS_ASSET` with `netProceedsInr` instead of `costBasisInr`, causing ledger `HOLDINGS_ASSET` drift on gains/losses.
   - *Fix*: Split into balanced double-entry records: `TRADE_SELL_COST` (`costBasisInr`), `TRADE_SELL_GAIN`/`TRADE_SELL_LOSS` (`grossGainOrLoss`), and `TRADE_CHARGES` (`totalChargesInr`).
   - *Retest*: `PASS` (`sellingWithoutHoldingIsRejectedAndEveryLedgerGroupBalances`).

4. **[HIGH — EXECUTION] `modifyOrder` ignored `quantity` and did not adjust `reservedBalance`** (`ExecutionEngineService.java`)
   - *Finding*: Modifying `limitPrice` or `quantity` on an open `BUY` order did not recalculate `reservedAmountInr` or verify available funds.
   - *Fix*: Atomically recalculates reservation delta under pessimistic account lock and rejects insufficient balance.
   - *Retest*: `PASS` (`modifyOrderAdjustsReservedBalanceAndRejectsInsufficientFunds`).

5. **[MEDIUM — EXECUTION] `BUY MARKET` slippage buffer & `GTT` validation** (`ExecutionEngineService.java`)
   - *Finding*: Exact-balance `BUY MARKET` orders could fail at fill time due to 2 bps slippage not being reserved; `GTT` lacked `limitPrice` validation.
   - *Fix*: Added 2 bps slippage buffer on `BUY MARKET` reservations and enforced `limitPrice > 0` for `GTT`.

6. **[MEDIUM — SECURITY / API]**
   - Added JSON `401 Unauthorized` `AuthenticationEntryPoint` in `SecurityConfig.java`.
   - Clamped ledger pagination `size` to `[1, 200]` in `AccountController.java`.
   - Added numeric validation and bounds checks in `RiskController.java`.
   - Validated `BUY`/`SELL` sides in `SimulationController.java`.
   - Added honest `requestedTimeframe` + `timeframe: "1D"` response metadata in `MarketController.java`.

---

## 3. Verification Matrix

| Area / Check | Result | Evidence |
|---|---|---|
| Backend Maven Compile & Package | `PASS` | `tradex-backend-1.0.0-SNAPSHOT.jar` built (73 MB, exit 0) |
| Backend Integration Tests (`mvn -o test`) | `PASS` | **11/11 passed, 0 failed, 0 errors** (Spring Boot 3.4.3, Java 21, H2 PostgreSQL mode) |
| Frontend TypeScript + Vite Build (`npm run build`) | `PASS` | `tsc -b && vite build` exited 0 in 925 ms |
| Frontend Navigation Links / Route Parity | `PASS` | 16 sidebar nav items mapped to 19 routes in `App.tsx`, 0 `console.log` |
| Frontend Unit / Component Tests (Vitest) | `NOT TESTED` | No `*.test.tsx` test files authored yet |
| Live Docker Compose Up / Down | `BLOCKED` | Sandbox blocks `~/.docker/config.json` and CLI socket access |
| Live PostgreSQL Flyway Runtime Validation | `BLOCKED` | Docker/Postgres runtime execution not run inside sandbox |
| Live Browser Acceptance Screenshots | `NOT TESTED` | Requires running backend + frontend + browser session |
| Coinbase / Frankfurter Live Network Calls | `BLOCKED` | Outbound network disabled in sandbox |
| Rate Limiting Middleware | `NOT TESTED` | Not yet implemented (Spring filter / Bucket4j recommended for production) |
| Persistent Replay Simulation Storage | `FAIL` (Known Gap) | `SimulationController` currently stores sessions in-memory (`ConcurrentHashMap`) instead of `simulation_sessions` table |

---

## 4. Backend Test Summary (11/11 PASS)

- `registrationCreatesIndependentPaperAccountWithDefault50LakhsAndBalancedLedger` — `PASS`
- `marketBuyAndSellUpdatesHoldingsCashAndRealizedPnl` — `PASS`
- `limitOrderReservesFundsAndCancelReleasesThem` — `PASS`
- `multiUserIsolationPreventsCrossAccountOrderAccess` — `PASS`
- `insufficientFundsRejectedWithoutMutatingBalance` — `PASS`
- `accountResetRequiresConfirmationAndPreservesAudit` — `PASS`
- `accountResetClearsHoldingsAndCancelsOpenOrders` — `PASS`
- `modifyOrderAdjustsReservedBalanceAndRejectsInsufficientFunds` — `PASS`
- `sellingWithoutHoldingIsRejectedAndEveryLedgerGroupBalances` — `PASS`
- `refreshTokenRotationRevokesPreviousToken` — `PASS`
- `watchlistItemBelongsOnlyToOwningWatchlist` — `PASS`

---

## 5. Market-Data Integrity Statement

- **Crypto (`BTC`, `ETH`, `SOL`, `BNB`, `XRP`)**: Uses free Coinbase public spot API (`LIVE`) with automatic fallback to clearly labeled `SIMULATED` mode.
- **FX (`USD/INR`, `INR/USD`)**: Uses free Frankfurter ECB API (`LIVE`) with clearly labeled `SIMULATED_BASELINE` fallback.
- **Equities & Indices (`NSE`, `BSE`, `NASDAQ`, `NYSE`)**: Clearly tagged `SIMULATED` (no free authorized real-time exchange feed). Never fabricated as `LIVE`.
- **Economic Calendar**: Unverified `actual`/`forecast`/`previous` figures are explicitly shown as `UNAVAILABLE`.

---

## 6. Remaining Risks & Recommended Next Steps

1. Persist `SimulationController` sessions/orders into existing `simulation_sessions` & `simulation_orders` tables.
2. Add Vitest + React Testing Library specs for critical frontend components (`LoginPage`, `TradingTerminalPage`, `RiskCalculatorPage`).
3. Add HTTP rate limiting (e.g., per-IP / per-user token bucket) on `/api/v1/auth/**` and `/api/v1/orders/**`.
4. Run full Docker Compose + Flyway PostgreSQL verification and Playwright browser acceptance tests on host.
5. Note: Not production-ready for real-money trading (strictly paper-trading educational platform).

---

## 7. Exact Commands to Start & Stop

```bash
# Start full stack via Docker Compose
cp .env.example .env
./scripts/start.sh

# Stop full stack
./scripts/stop.sh

# Manual backend tests & run
cd backend
mvn test
mvn spring-boot:run

# Manual frontend build & dev server
cd frontend
npm run build
npm run dev
```

Endpoints: Frontend `http://localhost:3001`, Backend `http://localhost:8081`, Swagger `http://localhost:8081/swagger-ui.html`.

# TradeX v1.2.0 — Advanced Execution Engine

> **Disclaimer:** TradeX is a strictly **paper-trading-only** financial learning and simulation platform. It does not execute real-money trades, connect to live brokerages, or represent synthetic order-book data as real exchange market depth.

## Release Overview
TradeX `v1.2.0` introduces an advanced, concurrency-safe simulated order execution engine across Phase 1 (Execution Safety & Risk Enforcement), Phase 2 (Synthetic Level 2 Depth, Multi-Level Partial Fills & Square-Root Market Impact), and Phase 2.1 (Snapshot Integrity, Controlled Replenishment & Scenario Isolation). All changes build on the existing modular monolith architecture using free, open-source components only.

## Major Features & Improvements

### Execution Engine Safety (Phase 1 & 1.1)
- Strict pessimistic lock ordering (`trading_accounts` → `orders` → `holdings` → `order_book_levels`).
- Centralized `OrderStateMachine` preventing illegal transitions and double-fills.
- Explicit `TransactionTemplate` (`PROPAGATION_REQUIRES_NEW`) eliminating Spring `@Transactional` self-invocation bypass in scheduled matching and expiry sweeps.
- Dead-letter failure tracking (`ExecutionFailureRecorder`, bounded retry policy up to 5 attempts).
- `STOP_LIMIT` trigger latching and price-relationship revalidation on `modifyOrder()`.
- Pre-trade risk enforcement (`RiskValidationService`, `risk_audit_events`) including IST (`Asia/Kolkata`) trading-day realized P&L daily-loss limits.

### Synthetic 5-Level Order Book (`SIMULATED_DEPTH`)
- Deterministic 5 `BID` / 5 `ASK` level generation with `HIGH`, `MEDIUM`, and `THIN` liquidity tiers.
- Four configurable execution scenarios: `NORMAL`, `VOLATILE`, `THIN_LIQUIDITY`, and `ZERO_SLIPPAGE`.
- Controlled deterministic replenishment: depleted books remain depleted during the cooldown (`tradex.execution.depth-replenish-seconds=30`) and replenish only after the interval elapses or `referencePrice` ticks.
- Strictly scenario-scoped active snapshot and history queries with DB-enforced `UNIQUE(instrument_id, snapshot_seq)`.
- Every snapshot and fill explicitly carries `source = "SIMULATED_DEPTH"` and a disclaimer.

### Multi-Level Partial Fills & Liquidity Exhaustion
- Price-time priority level walking across eligible book levels producing granular `order_fills` rows.
- Strict limit-price protection for `LIMIT`, `STOP_LIMIT`, and `GTT` orders.
- **Approved `MARKET` liquidity-exhaustion behavior:** Executes available quantity, preserves completed fills and `filledQuantity`, cancels the unfilled remainder, releases only unused reservation, sets `remainingQuantity = 0`, sets status to `CANCELLED`, and records `LIQUIDITY_EXHAUSTED`.
- Proportional reservation release on cancellation after partial fills; double-cancel rejected (`400`).
- Weighted `averageFillPrice` computed from unrounded slice notionals (`execPrice * sliceQty`, scale 6).

### Market Impact & Slippage Model
- Square-root market impact model (`MarketImpactModel`) separating `referencePrice`, `executablePrice`, and `executionPrice`.
- Configurable `spreadMultiplier`, `impactCoefficientK`, `volatilityMultiplier`, and `maxImpactBps` cap.

### Idempotent Double-Entry Ledger
- Added `ledger_transactions` keyed by `UNIQUE(idempotency_key)` (e.g., `"FILL:" + fillId + ":<LEG>"`) with `CHECK(total_debit = total_credit)`.
- Prevents duplicate cash debits/credits, charges, holding updates, and realized P&L postings.

### New API Endpoints
- `GET /api/v1/markets/depth/{symbol}?exchange=&scenario=` (public; backward-compatible alias at `/api/v1/market/depth/{symbol}`)
- `GET /api/v1/markets/depth/{symbol}/history?exchange=&scenario=&limit=` (public; `limit` clamped `1..50`)
- `GET /api/v1/execution/scenarios` (JWT required)
- `GET /api/v1/orders/{id}/fills` (owner JWT; `404` cross-user)
- `GET /api/v1/orders/{id}/execution-summary` (owner JWT; `404` cross-user)
- `POST /api/v1/orders?scenario=` (optional scenario parameter, default `NORMAL`)

### Frontend Improvements
- **`OrderBookPanel.tsx`**: 5-level bid/ask depth bars, `SIMULATED_DEPTH` badge, liquidity tier badge, scenario selector, spread bps indicator, click-to-prefill limit price.
- **`OrderFillsModal.tsx`**: Partial-fill progress bar, avg execution price, remaining quantity, weighted slippage/impact bps, slice table, inline `role="alert"` error state with `Retry`.
- **`TradingTerminalPage.tsx` & `OrdersPage.tsx`**: Integrated order book, `Fills` button, partial-fill progress indicators, and quote/order refresh synchronization.

## Database Migrations (`V5`–`V7`, Strictly Additive)
- `V5__execution_phase1_safety.sql` — `orders` (`version`, `triggered_at`, `expires_at`), `risk_limits` extensions, `risk_audit_events`, `execution_dead_letters`.
- `V6__simulated_depth_and_partial_fills.sql` — `execution_scenarios`, `simulated_order_books`, `order_book_levels`, `order_fills`, `execution_events`, `ledger_transactions`.
- `V7__order_book_snapshot_integrity.sql` — `UNIQUE (instrument_id, snapshot_seq)` (`uq_sim_ob_inst_seq`) and `idx_sim_ob_inst_scenario_seq`.

## Verification Results
- **Backend (`mvn -o test`):** `43/43 PASS` (`BUILD SUCCESS`)
- **Frontend (`vitest run`):** `25/25 PASS`
- **Frontend Production Build (`tsc -b && vite build`):** `PASS`
- **Live PostgreSQL 16.16 SQL Reconciliation (historical pre-release run):** `0` violations across all 7 checks (`unbalanced_ledger_groups`, `unbalanced_ledger_tx`, `negative_account_balances`, `negative_holdings`, `negative_ob_levels`, `fill_qty_mismatches`, `dup_snapshot_seqs`).
- **Real Chrome Acceptance (historical pre-release run):** `0` console errors/warnings, `56/56` HTTP OK on `/trading`, `/orders`, and `/learning`.

## Known Limitations
- **NSE/BSE Holiday Calendar (L-1):** `MarketHolidayCalendar` enforces official 2026–2027 NYSE and Nasdaq full-day holidays; for NSE/BSE it enforces weekend closures only because no fabricated annual circular dates are hardcoded. Authoritative future source: `https://www.nseindia.com/resources/exchange-communication-holidays`.
- **Market Session Enforcement Default:** `tradex.execution.enforce-market-session` defaults to `false` for uninterrupted simulation and can be enabled via configuration.
- **Simulated Depth:** Order books are deterministically synthesized for education and do not reflect live exchange liquidity.

## Upgrade Notes
- All migrations (`V5`–`V7`) are strictly additive and preserve existing users, balances, orders, holdings, trades, ledger entries, and Learning Academy content.
- Existing `v1.0.7` database backup remains intact (`SHA-256: 13caf42dc69346c1a4b87495b863ef253efaa06dae736925a003d6ea7c40c65b`).

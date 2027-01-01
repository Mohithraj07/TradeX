# TradeX v1.2.0 — Release Verification Report

**Release:** `v1.2.0`
**Target Branch:** `main` (`640cb2c60ed71c87a6218ad82c8499f70966b401` prior to release docs commit)
**Verdict:** **`READY FOR RELEASE`**

## 1. Fresh Release-Time Verification
- **Git pre-release check:** `main` == `origin/main` == `640cb2c60ed71c87a6218ad82c8499f70966b401`, working tree clean, no existing `v1.2.0` tag.
- **Existing tags intact:** `v1.0.7` (`b158532abec471bf046e5b0babbd8476c4e4e828`), `v1.1.0` (`577090dd26010474cacf1f8be062a392d9e2a3ba`).
- **Live runtime health:** `http://localhost:8081/actuator/health` → `{"status":"UP"}`; `http://localhost:3001/` → HTTP `200`.
- **Backend automated tests (`mvn -o test`):** **`43/43 PASS`** (`BUILD SUCCESS`).
- **Frontend automated tests (`vitest run`):** **`25/25 PASS`**.
- **Frontend production build (`tsc -b && vite build`):** **`PASS`**.

## 2. Historical Pre-Release Evidence (Unchanged Code `640cb2c`)
- **Live PostgreSQL 16.16 Flyway history:** `V1`–`V7`, all `success = t`.
- **Live PostgreSQL constraints:** 25 constraints across all 6 Phase 2 tables including `uq_sim_ob_inst_seq`, `uq_ob_level`, `uq_order_fill_seq`, `ledger_transactions_idempotency_key_key`, `chk_ledger_tx_balanced`.
- **Independent SQL financial reconciliation:** `0` violations across all 7 checks (`unbalanced_ledger_groups`, `unbalanced_ledger_tx`, `negative_account_balances`, `negative_holdings`, `negative_ob_levels`, `fill_qty_mismatches`, `dup_snapshot_seqs`).
- **Real Chrome browser acceptance:** `0` console errors/warnings, `56/56` HTTP OK (`/trading`, `/orders`, `/learning`).
- **Independent final pre-merge review:** `APPROVED FOR MERGE` (`0` critical, `0` high, `0` medium, `1` documented low limitation `L-1`).

## 3. Known Limitations
- NSE/BSE holiday calendar enforces weekends only until official annual circular dates are imported (no fabricated dates).
- Synthetic order-book data is explicitly labeled `SIMULATED_DEPTH`.
- `tradex.execution.enforce-market-session` defaults to `false`.

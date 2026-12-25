# TradeX v1.0.7 — Financial Integrity Report

- **Paper Trading Only**: Zero broker SDKs, zero real-money execution pathways.
- **Exact Arithmetic**: Java `BigDecimal` + PostgreSQL `NUMERIC` throughout all financial packages (`ZERO` `double`/`float` usages).
- **Live PostgreSQL Ledger Check (2026-12-25)**:
  - `total_entries`: **`44`**
  - `groups`: **`22`**
  - Unbalanced groups (`DEBIT != CREDIT`): **`0`**
- **Verified Accounting Controls**:
  - Initial default virtual capital: `₹50,00,000.00` (configurable).
  - `BUY MARKET` reserves 2 bps slippage buffer; `SELL` splits `TRADE_SELL_COST`, `TRADE_SELL_GAIN`/`LOSS`, and `TRADE_CHARGES`.
  - `LIMIT`/`STOP_LOSS`/`STOP_LIMIT` reserve cash/quantity atomically under `PESSIMISTIC_WRITE` locks; `modifyOrder` adjusts reservation deltas; double-cancel rejected (`400`).
  - Short selling disabled (`400`).
  - Client + server `idempotencyKey` prevents duplicate execution.
  - Confirmed account reset cancels pending orders and writes off holdings cleanly via `ACCOUNT_RESET_HOLDING` ledger entries.

# TradeX — Financial Workflow & Reconciliation Report

- **Exact Arithmetic**: Zero `double`/`float` usage across `account`, `ledger`, `order`, `execution`, `portfolio`, and `risk` packages (Java `BigDecimal` + PostgreSQL `NUMERIC`).
- **Global SQL Double-Entry Ledger Check**:
  - `32` persisted `ledger_entries` checked across all groups.
  - **`0` unbalanced groups** (`SUM(DEBIT) == SUM(CREDIT)`).
- **Verified Live Browser & API Workflows**:
  - Default initial virtual capital: **`₹50,00,000.00`**.
  - `MARKET BUY` → debits cash, creates holding, creates balanced `HOLDINGS_ASSET` / `CASH_AVAILABLE` / `TRADING_CHARGES_EXPENSE` ledger entries.
  - `MARKET SELL` → credits net proceeds, updates holding qty & realized P&L, splits `TRADE_SELL_COST`, `TRADE_SELL_GAIN`/`LOSS`, `TRADE_CHARGES`.
  - `LIMIT BUY` → reserves cash, `modifyOrder` adjusts reservation atomically, `Cancel` releases reservation exactly once, double-cancel rejected (`400`).
  - Short selling without holding rejected (`400`).
  - Duplicate `idempotencyKey` returns original order (zero duplicate execution).
  - Account reset requires explicit confirmation (`400` without checkbox), cancels pending orders, writes off holdings cleanly via `ACCOUNT_RESET_HOLDING` ledger entries.
- **FX Reference Rate**: `USD/INR = 92.89` (`FRANKFURTER_ECB`, accurately labelled `DAILY_REFERENCE`).

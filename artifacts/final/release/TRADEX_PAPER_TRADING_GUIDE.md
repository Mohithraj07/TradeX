# TradeX v1.0.7 — Paper Trading Guide

## Virtual Capital
Every registered user receives an isolated paper account defaulting to **`₹50,00,000.00`**. Leverage, margin, short selling, and derivatives are disabled by default.

## Order Types
- **`MARKET`**: Executes immediately at simulated bid/ask price with a 2 bps simulated slippage buffer.
- **`LIMIT`**: Executes only when market price reaches your limit price or better. Stays `OPEN` until matched or cancelled.
- **`STOP_LOSS`**: Waits in `TRIGGER_PENDING` until the trigger price is hit.
- **`STOP_LIMIT`**: Triggers a limit order once trigger price is reached.

## Reservations & Cancellation
- Open `BUY` orders atomically reserve `estimated order value + simulated charges` (in INR equivalent).
- Open `SELL` orders reserve holding quantity (cannot sell more than owned).
- Cancelling releases the remaining reservation **exactly once** (double-cancel is rejected).

## Simulated Charges & Multi-Currency Accounting
- Exchange charges (brokerage, STT, exchange transaction fee, SEBI fee, stamp duty, GST) are **configurable educational estimates** stored in PostgreSQL `charge_configurations`.
- US equities and crypto preserve their original `USD` transaction price and FX conversion rate (`FRANKFURTER_ECB`, `DAILY_REFERENCE`) alongside INR-equivalent valuations.

## Double-Entry Immutable Ledger
Every fill and reset appends balanced `DEBIT`/`CREDIT` entries (`TRADE_BUY`, `TRADE_SELL_COST`, `TRADE_SELL_GAIN`/`LOSS`, `TRADE_CHARGES`, `ACCOUNT_RESET_HOLDING`). Audit records are never deleted.

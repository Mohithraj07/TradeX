# TradeX v1.0.7 — User Guide

> **Paper Trading Only**: Every account, balance, and order in TradeX uses **virtual capital** for financial education. No real money or live brokers are connected.

## Getting Started
1. **Register (`/register`)**: Create your own private account. Default starting virtual capital is **`₹50,00,000.00`** (configurable on signup).
2. **Sign In (`/login`)**: Authenticate with your email/username and password. Expired access tokens refresh automatically using single-flight refresh tokens.
3. **Theme Toggle**: Switch between **Dark** and **Light** mode in the sidebar footer (persists across reloads).

## Core Screens
- **Dashboard (`/`)**: Portfolio equity, available & reserved cash, invested value, total/realized P&L, global market sessions (`NSE`, `BSE`, `NASDAQ`, `NYSE`, `CRYPTO`), Top Gainers & Top Losers.
- **Markets (`/markets`)**: Browse and filter all 32 instruments by exchange or search symbol/name. Check the explicit data badge (`LIVE`, `SIMULATED`).
- **Trading Terminal (`/trading`)**: Interactive candlestick chart (TradingView Lightweight Charts) with `SMA 20` and `EMA 12` toggles, accessible symbol search, `BUY`/`SELL` order ticket (`MARKET`, `LIMIT`, `STOP_LOSS`, `STOP_LIMIT`), and live Orders/Holdings tables.
- **Orders (`/orders`)**: Track order lifecycle (`OPEN`, `FILLED`, `CANCELLED`, `REJECTED`) and cancel pending orders.
- **Holdings (`/holdings`)**: Multi-currency holdings valuation in INR with average buy price, FX rate, unrealized/realized P&L.
- **Watchlists (`/watchlists`)**: Create, rename, add/remove instruments, and delete custom private watchlists.

## Learning & Analysis Suite
- **Market Heatmap (`/heatmap`)**: Interactive performance tiles filterable by exchange.
- **Risk Calculator (`/risk-calculator`)**: Exact position sizing, R:R ratio, and simulated charges formatted in `INR` (`NSE`/`BSE`) or `USD` (`NASDAQ`/`NYSE`/`CRYPTO`).
- **Replay Simulator (`/simulation`)**: Persistent bar-by-bar historical replay that prevents look-ahead bias.
- **Performance Coach (`/coach`)**: Local rule-based educational feedback (no paid AI APIs).
- **Analytics (`/analytics`)**: Win rate, profit factor, gross profit/loss, and total simulated charges.
- **Trading Journal (`/journal`)**: Private trade notes, strategies, and lessons learned.
- **News (`/news`) & Econ Calendar (`/calendar`)**: Educational items and public event schedules (`UNAVAILABLE` where figures are unverified).
- **Learning Centre (`/learning`)**: 6 formatted educational modules with completion tracking.
- **Settings (`/settings`)**: Reset virtual paper balance (requires explicit confirmation; audit ledger is never deleted).

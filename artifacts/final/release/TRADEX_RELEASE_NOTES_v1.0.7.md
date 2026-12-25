# TradeX Release Notes — v1.0.7

**Release Date**: 2026-12-25  
**Recommendation**: `READY WITH LIMITATIONS` (Paper Trading Only)

## Highlights
- Complete multi-user, multi-market (`NSE`, `BSE`, `NASDAQ`, `NYSE`, `CRYPTO`) paper trading & financial learning platform built with **100% free/open-source technologies**.
- Immutable double-entry ledger (`BigDecimal` / PostgreSQL `NUMERIC`), pessimistic locking, idempotency keys, configurable charges, and multi-currency INR valuation.
- Single-flight JWT refresh token rotation & safe expiry handling (no fabricated `₹0.00` balances).
- Persistent PostgreSQL historical replay simulator (`simulation_sessions`, `simulation_orders`) with look-ahead bias prevention.
- Functional **Dark & Light mode** (with chart theme sync and `localStorage` persistence).
- Responsive across desktop, laptop, tablet (`768×1024`), and mobile (`390×844` / `360×800`) with slide-over navigation drawer.

## Key Fixes Verified in v1.0.7
- Fixed PostgreSQL `GET /api/v1/instruments` HTTP `500` (`upper(bytea)`).
- Fixed cross-user watchlist item deletion IDOR.
- Fixed account reset leaving active holdings/orders.
- Fixed `SELL` ledger cost-basis split & `modifyOrder` reservation delta.
- Reclassified Frankfurter/ECB FX rates to `DAILY_REFERENCE`.
- Replaced raw Markdown in Learning Centre with safe React Markdown renderer.
- Fixed `DEF-001` (Light mode), `DEF-002` (tablet `768px` clipping), `DEF-003` (USD Risk Calculator formatting), and `DEF-004` (a11y labels / `0` console warnings).

## Verified Results
- Backend tests: `15 / 15 PASS`
- Frontend tests: `18 / 18 PASS`
- Production build: `PASS`
- Live API sweep: `60 / 60 PASS`
- Exhaustive UI matrix: `69 / 69` (`68 PASS`, `1 FIXED AND RETESTED`)
- Backup & isolated restore test: `PASS` (`0` unbalanced ledger groups)

## Known Limitations
- Equities/indices (`NSE`, `BSE`, `NASDAQ`, `NYSE`) run in transparently labelled `SIMULATED` mode (no free authorized live feeds).
- Pre-fix live DB `BTC` row retains its original seed `previous_close` (`chg%: -48.841%`).
- Local dev defaults require strong secrets + TLS before any public internet hosting.

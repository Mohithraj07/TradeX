# TradeX — Defects & Fixes Log

## Fixed & Retested During Project Audits
- **P0 — `GET /api/v1/instruments` HTTP 500 on PostgreSQL (`upper(bytea)`)** → Fixed with null-safe Java filtering in `InstrumentController.java`. **Retested: `PASS` (32 instruments)**.
- **Critical — Cross-user watchlist item deletion IDOR** → Fixed ownership check in `WatchlistController.java` (`403`). **Retested: `PASS`**.
- **Critical — Account reset leaving free holdings/orders** → Fixed in `AccountService.java` (cancels pending orders, writes off holdings cleanly). **Retested: `PASS`**.
- **High — `SELL` ledger cost-basis drift** → Split into `TRADE_SELL_COST`, `TRADE_SELL_GAIN`/`LOSS`, `TRADE_CHARGES`. **Retested: `PASS` (0 unbalanced groups)**.
- **High — `modifyOrder` ignoring `quantity` & reservation delta** → Fixed atomically under pessimistic lock. **Retested: `PASS`**.
- **High — Bogus crypto `-48%` to `-69%` % change against seed price** → Fixed baseline anchoring on first live Coinbase fetch. **Retested: `PASS`**.
- **Medium — ECB FX rates labelled `LIVE`** → Reclassified to `DAILY_REFERENCE`. **Retested: `PASS`**.
- **Medium — In-memory `SimulationController`** → Migrated to PostgreSQL `simulation_sessions` / `simulation_orders`. **Retested: `PASS`**.
- **Medium — Expired JWT displaying misleading `₹0.00`** → Added single-flight refresh + safe `/login` redirect + `—` fallback. **Retested: `PASS`**.
- **UX — Raw Markdown in Learning Centre** → Replaced with safe React Markdown renderer. **Retested: `PASS`**.
- **UX — Missing mobile navigation drawer** → Added slide-over drawer (`390x844` / `360x800`). **Retested: `PASS`**.
- **A11y — Trading Terminal search input warning** → Added label, `id`, `name`, `type="search"`, `autoComplete="off"`. **Retested: `PASS` (0 console messages)**.

## Defects Discovered in Exhaustive QA — ALL FIXED AND RETESTED
| ID | Severity | Area | Description | Status |
|---|---|---|---|---|
| `DEF-001` | `MEDIUM` | AppShell Theme Toggle | Clicking `Light` changed label only; added `html.light` overrides, `localStorage` persistence, and chart theme support | `FIXED AND RETESTED` |
| `DEF-002` | `MEDIUM` | Dashboard `768x1024` | `Global Market Sessions` clipped badges; changed `sm:grid-cols-5` → `sm:grid-cols-2 lg:grid-cols-5` | `FIXED AND RETESTED` |
| `DEF-003` | `LOW` | Risk Calculator | Showed `₹` for `NASDAQ`; switched to dynamic `formatPrice(val, currency)` | `FIXED AND RETESTED` |
| `DEF-004` | `LOW` | Accessibility | Added `aria-label` on Watchlists delete button and `id`/`name`/labels on Markets, Journal, Simulation (`0` console warnings) | `FIXED AND RETESTED` |

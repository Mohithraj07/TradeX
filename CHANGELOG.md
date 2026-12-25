# Changelog

## 1.0.1 — 2026-12-25 (Comprehensive Audit Fixes)
- **Security**: Fixed IDOR in `WatchlistController.removeItem` (now verifies `item.watchlistId` matches owned watchlist); added JSON `401 Unauthorized` entry point; clamped ledger pagination `size` to `[1, 200]`.
- **Financial Integrity**: Fixed `AccountService.resetAccount` to cancel pending orders and write off active holdings via balanced `ACCOUNT_RESET_HOLDING` ledger entries; fixed `ExecutionEngineService.modifyOrder` to recalculate and lock `reservedBalance`; added 2 bps slippage reservation buffer on `BUY MARKET`; split `SELL` ledger entries into `TRADE_SELL_COST`, `TRADE_SELL_GAIN`/`LOSS`, and `TRADE_CHARGES`; validated `GTT` limit price.
- **Validation**: Hardened numeric validation in `RiskController` and side validation in `SimulationController`; surfaced `requestedTimeframe` metadata in `MarketController`.
- **Testing & Docs**: Expanded backend integration tests from 6 to **11/11 passing**; created `artifacts/final/TRADEX_AUDIT_REPORT.md`.

## 1.0.0 — 2026-12-25
- Initial greenfield release of **TradeX** (Multi-User, Multi-Market Paper Trading & Financial Learning Platform).
- Added Spring Boot 3.4.3 modular monolith backend (`com.tradex`), Flyway migrations (`V1`, `V2`), double-entry ledger, multi-market execution engine, Coinbase/Frankfurter free adapters, WebSocket quote broadcast, and OpenAPI/Swagger documentation.
- Added React 19 + TypeScript + Vite + Tailwind CSS + TradingView Lightweight Charts frontend with 16 interactive screens and permanent `PAPER MODE` indicator.
- Added Docker Compose infrastructure (PostgreSQL 16, Redis 7, backend, frontend).
- Added Spring Boot integration test suite verifying accounting integrity, idempotency, reservations, and multi-user tenant isolation.

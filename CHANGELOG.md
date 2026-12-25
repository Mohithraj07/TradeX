# Changelog

## 1.0.0 — 2026-12-25
- Initial greenfield release of **TradeX** (Multi-User, Multi-Market Paper Trading & Financial Learning Platform).
- Added Spring Boot 3.4.3 modular monolith backend (`com.tradex`), Flyway migrations (`V1`, `V2`), double-entry ledger, multi-market execution engine, Coinbase/Frankfurter free adapters, WebSocket quote broadcast, and OpenAPI/Swagger documentation.
- Added React 19 + TypeScript + Vite + Tailwind CSS + TradingView Lightweight Charts frontend with 16 interactive screens and permanent `PAPER MODE` indicator.
- Added Docker Compose infrastructure (PostgreSQL 16, Redis 7, backend, frontend).
- Added Spring Boot integration test suite verifying accounting integrity, idempotency, reservations, and multi-user tenant isolation.

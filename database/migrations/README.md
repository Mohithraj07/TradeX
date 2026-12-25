# TradeX Database Migrations

Authoritative Flyway migrations are located in:
`backend/src/main/resources/db/migration/`

- `V1__initial_schema.sql` — Full normalized PostgreSQL schema (users, accounts, instruments, market data, orders, trades, immutable double-entry ledger, holdings, watchlists, risk limits, journal, learning, simulation, fundamentals, news, economic calendar, daily snapshots).
- `V2__seed_reference_data.sql` — Exchanges, asset classes, configurable charge tables, baseline FX records, and educational learning modules.

All monetary fields use exact `NUMERIC` / `BigDecimal` precision. Binary floating-point types are prohibited.

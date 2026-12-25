# TradeX — API & Database Test Report

- **Live API Sweep Log**: [logs/api_sweep.log](logs/api_sweep.log)
- **Result**: **`60 / 60 PASS`, `0 FAIL`** against live `http://localhost:8081` backed by PostgreSQL 16.16 (`5435`) and Redis 7 (`6381`).
- **Controller Endpoints Discovered**: `58` (across all controllers in `com.tradex`).
- **Flyway Migrations**: `V1__initial_schema.sql` and `V2__seed_reference_data.sql` validated & applied cleanly; Hibernate `ddl-auto: validate` passed.
- **Persistence After Restart**: `users=4`, `orders=6`, `holdings=2`, `ledger_entries=32`, `sim_sessions=2`.
- **SQL Ledger Reconciliation**: `0` unbalanced entry groups across all 32 entries.
- **SafeRoute Preservation**: All SafeRoute containers (`5434`, `6380`, `8080`, `5173`) untouched and healthy.

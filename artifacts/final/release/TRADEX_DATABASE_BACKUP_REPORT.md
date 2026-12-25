# TradeX v1.0.7 — Database Backup & Restoration Report

- **Timestamp (UTC)**: `2026-12-25T15:32:02Z`
- **PostgreSQL Version**: `16.16` (`tradex-postgres`, port `5435->5432`)
- **Backup Method**: `pg_dump -U tradex -d tradex -Fc` (PostgreSQL custom format preserving schema, data, indexes, constraints)
- **Backup File**: `artifacts/final/release/backups/tradex_v1.0.7_20261225T153202Z.dump`
- **Backup Size**: `297K` (`304kB` transferred)
- **SHA-256 Checksum**: `13caf42dc69346c1a4b87495b863ef253efaa06dae736925a003d6ea7c40c65b`
- **Checksum File**: `artifacts/final/release/backups/tradex_v1.0.7_20261225T153202Z.dump.sha256`

## Isolated Restoration Verification (`PASS`)
Restored into temporary database `tradex_restore_verify` (never over live `tradex`):

| Metric | Source (`tradex`) | Restored (`tradex_restore_verify`) | Match |
|---|---:|---:|---|
| `users` | `6` | `6` | `PASS` |
| `orders` | `8` | `8` | `PASS` |
| `holdings` | `3` | `3` | `PASS` |
| `ledger_entries` | `44` | `44` | `PASS` |
| `simulation_sessions` | `2` | `2` | `PASS` |
| `flyway_schema_history` | `v2` | `v2` | `PASS` |
| Unbalanced ledger groups | `0` | `0` | `PASS` |

Temporary database `tradex_restore_verify` and temp files inside the container were dropped immediately after verification. Live `tradex` DB and SafeRoute containers remained untouched.

# TradeX v1.0.7 — Release Manifest

| Field | Value |
|---|---|
| **Version** | `v1.0.7` |
| **Release Date** | `2026-12-25` |
| **Git Branch** | `main` |
| **Pre-Tag Commit Hash** | `f95b5c1` |
| **Annotated Release Tag** | `v1.0.7` *(local only, not pushed)* |
| **Backup Exclusion** | `artifacts/final/release/backups/` and `*.dump` excluded in `.gitignore` |
| **Java** | OpenJDK `21.0.12.1` LTS (Temurin, arm64) |
| **Maven** | Apache Maven `3.10.0` |
| **Node.js / npm** | `v26.10.0` / `12.2.2` |
| **PostgreSQL** | `16.16` (Docker port `5435->5432`) |
| **Redis** | `7` (Docker port `6381->6379`) |
| **Docker Engine** | `29.10.2` |
| **Backend Tests** | `15 / 15 PASS` |
| **Frontend Tests** | `18 / 18 PASS` |
| **Production Build** | `PASS` (`tsc -b && vite build`) |
| **Live API Sweep** | `60 / 60 PASS` |
| **Backup File** | `artifacts/final/release/backups/tradex_v1.0.7_20261225T153202Z.dump` (`297K`) |
| **Backup SHA-256** | `13caf42dc69346c1a4b87495b863ef253efaa06dae736925a003d6ea7c40c65b` |
| **Restore Verification** | **`PASS`** (`users=6`, `orders=8`, `holdings=3`, `ledger=44`, `sim_sessions=2`, `flyway=v2`, `0` unbalanced groups) |
| **Release Recommendation** | **`READY WITH LIMITATIONS`** |

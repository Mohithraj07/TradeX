# TradeX v1.1.0 — Database Migration Report

- **Migration File**: `backend/src/main/resources/db/migration/V3__onboarding_profiles.sql`
- **Live PostgreSQL Verification**: `Successfully applied 1 migration to schema "public", now at version v3 (0.024s)` (PostgreSQL 16.16)
- **Changes (Strictly Additive)**:
  - `ALTER TABLE user_profiles`: added nullable `state_region`, `preferred_language` (default `'en'`), `avatar_url`.
  - `CREATE TABLE trading_profiles` (unique FK `user_id -> users(id)`).
  - `CREATE TABLE financial_profiles` (unique FK `user_id -> users(id)` — range-only, optional).
  - `CREATE TABLE learning_preferences` (unique FK `user_id -> users(id)`).
  - `CREATE TABLE onboarding_status` (unique FK `user_id -> users(id)`).
- **Existing Data Preserved**: Verified zero rows dropped or altered (`orders=8`, `holdings=3`, `sim_sessions=2` unchanged; `flyway=3`).

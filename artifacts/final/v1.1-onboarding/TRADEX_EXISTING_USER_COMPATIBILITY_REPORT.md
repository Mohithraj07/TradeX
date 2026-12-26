# TradeX v1.1.0 — Existing-User Compatibility Verification

- **Additive Migration (`V3`)**: Only added nullable columns (`state_region`, `preferred_language`, `avatar_url`) to `user_profiles` and created 4 new optional tables.
- **Data Preserved**: Live PostgreSQL confirms `orders=8`, `holdings=3`, `sim_sessions=2`, `users=14`, `accounts=14` (strict 1:1 parity, zero duplicate accounts).
- **Opening Capital Protection**: Profile updates (`PUT /api/v1/profile/*`) cannot modify `initialCapital`, `availableBalance`, or create ledger deposits.
- **No Forced Onboarding**: Existing users without `onboarding_status` rows can log in normally and optionally complete preferences under `/settings`.

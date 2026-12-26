# TradeX v1.1.0 — Authentication & Existing-User Compatibility Report

- **Zero Breaking Changes**: Existing `User`, `UserProfile`, `UserSettings`, `TradingAccount`, `RefreshToken`, `JwtTokenProvider`, and `AuthService` are reused directly.
- **Backward-Compatible `RegisterRequest`**: Convenience 5-arg constructor retained so legacy clients and all 15 existing backend tests pass unchanged.
- **Existing Users Preserved**:
  - Original user IDs, emails, BCrypt password hashes, roles, virtual balances, orders, holdings, ledger entries, watchlists, journals, and learning progress are untouched.
  - Existing users are **never** forced through registration again, never receive duplicate simulation accounts, and never receive extra capital.
  - Optional profile completion is available anytime under `/settings`.
- **Single Atomic Account Creation**: User creation, preferences, optional financial profile, onboarding status, and exactly one `INITIAL_DEPOSIT` double-entry ledger group execute in a single `@Transactional` boundary.

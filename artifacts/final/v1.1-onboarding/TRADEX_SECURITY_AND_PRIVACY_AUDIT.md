# TradeX v1.1.0 — Security & Privacy Audit

- **Authentication**: Unauthenticated `GET /api/v1/profile` and `DELETE /api/v1/profile/financial` return `401`.
- **Ownership**: Every `/api/v1/profile/*` handler reads exclusively from `SecurityUtils.currentUserId()` (no user-ID path param → zero IDOR surface).
- **Sensitive Data Check**: `ZERO_SENSITIVE_FIELDS_COLLECTED` (no Aadhaar, PAN, passport, IFSC, UPI PIN, card number, CVV, bank account, or broker credentials).
- **Financial Profile Privacy**: Range-only brackets, optional/skippable, never logged, deletable anytime without affecting account balances.
- **Forgot Password**: Honestly documented as a local-mode informational stub (no paid email/SMS gateway).

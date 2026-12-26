# TradeX v1.1.0 — Privacy & Data Handling Report

- **Strictly Excluded Data**: Aadhaar, PAN, passport, bank account numbers, IFSC codes, UPI PINs, card numbers, CVV, banking passwords/OTPs, broker credentials, and exact salary/savings amounts are **never** requested or stored.
- **Range-Only Optional Financial Profile**: Stores only user-selected bracket codes (`BELOW_25K`, `25K_50K`, `50K_100K`, `100K_200K`, `ABOVE_200K`, etc.) when Step 3 is NOT skipped.
- **User Control**: Users can skip Step 3 during onboarding or delete their optional financial profile anytime via `DELETE /api/v1/profile/financial` (button in `/settings`).
- **Ownership & Logging**: Every `/api/v1/profile/*` endpoint is strictly scoped to `SecurityUtils.currentUserId()`. Financial profile values, passwords, and tokens are never logged.

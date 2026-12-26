# TradeX v1.1.0 — Automated Test Report

- **Backend Integration Suite (`mvn -o test`)**: **`17 / 17 PASS`** (27 JPA repositories, 0 failures, 0 errors)
  - Includes `fullSixStepRegistrationPersistsProfilesAndSingleOpeningLedgerEntry`
  - Includes `skippingFinancialProfileCreatesNoFinancialRowAndAllowsDeletion`
  - All 15 pre-existing v1.0.7 tests pass unchanged.
- **Frontend Test Suite (`npm test`)**: **`20 / 20 PASS`** (Vitest + React Testing Library + jsdom)
  - Includes redesigned `LoginPage` show/hide password & forgot-password notice
  - Includes full 6-step `RegisterPage` navigation, `Skip This Step`, `₹10,00,000` preset selection, and payload verification
  - All 18 pre-existing v1.0.7 tests pass unchanged.
- **Frontend Production Build (`npm run build`)**: **`PASS`** (`tsc -b && vite build`, 889 ms)

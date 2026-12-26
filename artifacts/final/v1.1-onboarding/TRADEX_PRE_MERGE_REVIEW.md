# TradeX v1.1.0 — Pre-Merge Git Review

**Date**: 2026-12-26  
**Repository**: `/Users/mohithrajs/Documents/TradeX`  
**Mode**: Read-Only (zero Git write operations performed)

---

## 1. Git State

| Field | Value |
|---|---|
| **Current Branch** | `feature/guided-onboarding-v1.1` |
| **`main` Branch SHA** | `b158532abec471bf046e5b0babbd8476c4e4e828` |
| **Feature Branch HEAD SHA** | `b158532abec471bf046e5b0babbd8476c4e4e828` *(all v1.1.0 changes currently uncommitted in working tree)* |
| **`v1.0.7` Tag Target SHA** | `b158532abec471bf046e5b0babbd8476c4e4e828` *(unchanged)* |
| **Modified Tracked Files** | `8` (`+1010 / -113` lines) |
| **Deleted Files** | `0` |
| **Untracked New Paths** | `3` (`backend/src/main/java/com/tradex/profile/`, `V3__onboarding_profiles.sql`, `artifacts/final/v1.1-onboarding/`) |
| **Secrets / DB Dumps in Tree** | **`NO_SECRETS_OR_DUMPS_IN_TREE`** |
| **New External Dependencies** | **`ZERO_NEW_DEPENDENCIES`** (`pom.xml` & `package.json` untouched) |

---

## 2. Change Review Summary

- **Backend**:
  - `RegisterRequest.java`: Extended backward-compatibly with optional v1.1.0 fields + retained 5-arg legacy constructor + `@DecimalMax("100000000.00")`.
  - `UserProfile.java`: Added nullable `stateRegion`, `preferredLanguage`, `avatarUrl`.
  - `AuthService.java`: Atomically persists trading/learning/onboarding rows and optional range-only `FinancialProfile` (only when not skipped and non-empty) inside existing `@Transactional register(...)` alongside exactly one `INITIAL_DEPOSIT` opening ledger entry.
  - `com.tradex.profile.*`: 4 new entities, 4 repositories, and `ProfileController` (`/api/v1/profile/*`) scoped strictly to `SecurityUtils.currentUserId()` (zero user-ID path params → zero IDOR surface; never alters virtual balance or creates duplicate accounts).
- **Database**:
  - `V3__onboarding_profiles.sql`: **`V3_STRICTLY_ADDITIVE`** — zero `DROP`, `TRUNCATE`, or `DELETE FROM` statements. Verified applied cleanly on PostgreSQL 16.16 (`flyway=3`, `0.024s`).
- **Frontend**:
  - `RegisterPage.tsx`: 6-step guided wizard with **Skip This Step**, capital presets + custom bounds, review screen, acknowledgements, and distinct React `key`s (`next-step-btn` / `submit-reg-btn`) fixing premature Step 6 alert.
  - `LoginPage.tsx`: 2-column dark fintech redesign with decorative SVG chart (no fake live quotes), show/hide password toggle, and honest local-mode forgot-password info panel.
  - `SettingsPage.tsx`: Optional Profile & Preferences summary + `DELETE /api/v1/profile/financial`.
- **Tests**:
  - `TradeXBackendIntegrationTest.java`: +2 tests (`17/17 PASS`).
  - `TradeX.test.tsx`: +2 tests (`20/20 PASS`).
- **Accidental Changes / Duplicate Implementations**: None found.

---

## 3. Database & Release Safety Confirmation

- `V3__onboarding_profiles.sql` is strictly additive (`V3_STRICTLY_ADDITIVE`).
- Live DB verified: `users=14`, `accounts=14` (1:1 parity), `orders=8`, `holdings=3`, `ledger_entries=60`, **`0` duplicate `INITIAL_DEPOSIT`**, **`0` unbalanced ledger groups**, `flyway=3`.
- `main` branch and `v1.0.7` tag are both unchanged at `b158532abec471bf046e5b0babbd8476c4e4e828`.
- **Women’s SafeRoute** files and containers are untouched.
- Backend tests (`17/17`), Frontend tests (`20/20`), Production build (`PASS`), and Chrome 5-viewport retest (`PASS`, `0` console/HTTP errors) are all verified.

---

## 4. Known Non-Blocking Limitations

1. **Forgot-Password**: `POST /api/v1/auth/forgot-password` and `/reset-password` remain local zero-cost informational stubs (no paid email/SMS gateway).
2. **Minor Chromium Diagnostics**: Non-blocking `[issue]`/`[verbose]` hints on password form `autocomplete`/hidden username association on Step 6.

---

## 5. Final Recommendation

### **`APPROVED WITH LIMITATIONS`**

*(All financial, security, migration, compatibility, automated, and browser gates pass with zero accidental changes or new dependencies. Ready to commit on `feature/guided-onboarding-v1.1` and merge to `main` whenever you approve.)*

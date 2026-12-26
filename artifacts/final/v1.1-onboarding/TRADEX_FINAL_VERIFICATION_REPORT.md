# TradeX v1.1.0 — Final Verification & Defect Closure Report

**Branch**: `feature/guided-onboarding-v1.1` (`main` and tag `v1.0.7` untouched; not committed/pushed)  
**Date**: 2026-12-26  
**Overall Verdict**: **`PASS — READY FOR MERGE APPROVAL`** *(with honest Forgot-Password limitation documented below)*

## 1. Automated & Build Totals
- **Backend (`mvn -o test`)**: **`17 / 17 PASS`** (27 JPA repositories, 0 failures, 0 errors)
- **Frontend (`npm test`)**: **`20 / 20 PASS`**
- **Production Build (`npm run build`)**: **`PASS`** (`tsc -b && vite build`, 873 ms)
- **Flyway Validation**: `V3__onboarding_profiles.sql` applied cleanly (`now at version v3`, `0.024s`)

## 2. Live Registration, Capital & Ledger Integrity (`PASS`)
- Unauthenticated `GET /api/v1/profile` → **`401`**
- Unauthenticated `DELETE /api/v1/profile/financial` → **`401`**
- Invalid capital rejected: `9999` → **`400`**, `100000001` → **`400`**
- Valid presets & min boundary verified (`201` + exact opening balance): `10000`, `100000`, `500000`, `1000000`, `5000000`
- Duplicate email rejected → **`409`**
- Optional financial profile saved when provided (`PUT`/signup) and deleted cleanly (`DELETE /api/v1/profile/financial` → `200`, omitted from non-null JSON, account balance unchanged)
- SQL integrity across **14 users / 14 accounts / 60 ledger entries**:
  - Duplicate `INITIAL_DEPOSIT` groups (`count(*) <> 2`): **`(0 rows)`**
  - Unbalanced ledger groups (`DEBIT != CREDIT`): **`(0 rows)`**
  - Existing records preserved: `orders=8`, `holdings=3`, `flyway=3`

## 3. Chrome Retest (`bundle index-XrqLxrSF.js`) — `PASS`
- **Step 5 → Step 6 fix verified**: No premature `"Password must be at least 8 characters."` alert on arrival at Step 6.
- **5-Viewport Responsive Sweep**: `1920×1080`, `1440×900`, `768×1024`, `390×844`, `360×800` — **zero horizontal overflow** on `/login` & `/register`.
- **Console / Network**: **0 console errors, 0 HTTP 4xx/5xx**.
- **Screenshots**:
  - Clean Step 6 (`1440×900`): `/Users/mohithrajs/.gemini/antigravity/brain/6a34c1bb-c0d9-4ba6-a425-d30b55667dcf/.system_generated/steps/186/media_0.png`
  - Step 6 (`768×1024`): `/Users/mohithrajs/.gemini/antigravity/brain/6a34c1bb-c0d9-4ba6-a425-d30b55667dcf/.system_generated/steps/198/media_0.png`
  - Step 6 (`360×800`): `/Users/mohithrajs/.gemini/antigravity/brain/6a34c1bb-c0d9-4ba6-a425-d30b55667dcf/.system_generated/steps/204/media_0.png`
  - `/login` (`360×800`): `/Users/mohithrajs/.gemini/antigravity/brain/6a34c1bb-c0d9-4ba6-a425-d30b55667dcf/.system_generated/steps/213/media_0.png`

## 4. Forgot-Password Status (Honest Limitation)
- `POST /api/v1/auth/forgot-password` and `/reset-password` are **local zero-cost informational stubs** (no paid email/SMS gateway is integrated). They are **not** a live email-token password reset workflow.

## 5. Minor Remaining Diagnostics (Non-Blocking)
- Browser reports minor `[issue]` / `[verbose]` hints on password form `autocomplete` / hidden username association on Step 6.
- Women’s SafeRoute containers remained completely untouched and healthy.

# TradeX Learning Academy — Fixes Report

**Date:** 2027-01-01
**Branch:** `feature/comprehensive-learning-centre` (no commit, push, merge, or tag performed)

## 1. Indian F&O STT Corrections (Task 1)
Updated `tax-stt-charges-records`, its Quiz Q1, and `ism-market-charges-overview` to **effective date `2026-04-01`**:
- **Futures (sale):** `0.02%` (Oct 2024–Mar 2026, historical) → **`0.05%`**, payable by seller.
- **Options (sale):** `0.1%` (Oct 2024–Mar 2026, historical) → **`0.15%`** of option premium, payable by seller.
- **Options (exercised):** `0.125%` (historical) → **`0.15%`** of intrinsic value, payable by purchaser.
- **Equity Delivery:** `0.1%` (buyer and seller — unchanged).
- **Equity Intraday:** `0.025%` (seller — unchanged).
- Worked examples and Quiz Q1 updated consistently (`0.05%` Futures STT).

## 2. Indian Capital Gains & Tax Law Update (Task 2)
Updated `tax-capital-gains-india` (and Quiz Q2) to **effective date `2026-04-01`**:
- Reflects **Income-tax Act, 2025** effective **1 April 2026** (Tax Year 2026–27 onward); **Income-tax Act, 1961** clearly labelled as governing earlier tax years and transitional proceedings.
- Maps old vs new sections explicitly:
  - **STCG (≤12 mo, STT paid):** Old Sec `111A` → New **Sec `196`** (`20%` + surcharge + 4% H&E cess; old Sec 87A rebate inapplicable).
  - **LTCG (>12 mo, STT paid):** Old Sec `112A` → New **Sec `198`** (`12.5%` above `₹1,25,000/tax year`, no indexation, pre-1 Feb 2018 grandfathering continues).
- Added updated **share-buyback taxation** (taxed as capital gains for shareholders effective 1 April 2026).
- Explicit non-tax-advice disclaimer added.

## 3. Source Reference Fixes (Task 3)
- Replaced **all 29 occurrences** of the broken `404` URL (`https://www.nseindia.com/investor/investor-education`) with live `200 OK` official URLs:
  - `https://www.nseindia.in/static/products-services/equity-derivatives-securities-transaction-tax` (**`200 OK`**, 8 refs — derivatives/STT lessons)
  - `https://www.nseindia.in/` (**`200 OK`**, 20 refs — general NSE lessons)
- Added verified `200 OK` government/regulatory URLs:
  - `https://www.indiabudget.gov.in/doc/Budget_Speech.pdf` (**`200 OK`**, 2 refs)
  - `https://www.incometax.gov.in/iec/foportal/help/all-topics/e-filing-services/objective-and-scope-new-act` (**`200 OK`**, 2 refs)
  - `https://scores.sebi.gov.in/` (**`200 OK`**, 1 ref — `ip-sebi-rights-scores`)
- Retained `https://www.incometaxindia.gov.in/en/sale-of-shares` (1 ref) with explicit note that automated clients receive `403` (WAF-protected, browser-accessible).
- Total source references: **`157`** across **`12`** unique verified URLs.

## 4. Lesson Expansion & Quiz Diversity (Task 4)
Expanded 3 concise lessons with meaningful beginner-friendly detail (no filler):
- `mf-structure-nav` — 4-tier SEBI trust structure + concrete NAV parity example.
- `if-index-passive-active` — Active vs Passive mechanics + long-term fee drag compounding.
- `rm-correlation-drawdown` — Correlated sector risk example + portfolio heat/circuit-breaker guardrails.

Added **16 new quiz questions** (`7` `MULTI_SELECT` + `9` `SCENARIO`) across core tracks:
- Previous distribution: `152` (`MCQ: 117`, `NUMERICAL: 33`, `MULTI_SELECT: 1`, `SCENARIO: 1`)
- New distribution: **`168`** (`MCQ: 117`, `NUMERICAL: 33`, **`MULTI_SELECT: 8`**, **`SCENARIO: 10`**)
- Zero existing questions removed; pre-submission answer secrecy preserved.

## 5. Git Hygiene (Task 5)
- Added `*.tsbuildinfo` to `.gitignore`.
- Untracked generated cache via safe index-only `git rm --cached frontend/tsconfig.tsbuildinfo` (local file preserved).

## 6. Verification Results
- **Curriculum JSON validation:** `VALIDATION_PASS` (`20` tracks, `49` modules, `76` lessons, `157` sources, `168` questions, `0` errors)
- **Backend Maven tests (`mvn -o test`):** **`21 / 21 PASS`** (17 existing + 4 `LearningAcademyIntegrationTest`)
- **Frontend Vitest tests (`npm test`):** **`21 / 21 PASS`**
- **Frontend production build (`npm run build`):** **`PASS`** (`tsc -b && vite build`, 1.05s)
- **Database & Docker:** Untouched by this task (not restarted, not reset).
- **Remaining non-blocking note:** Running `backend` Docker container still holds the previous image/seed until rebuilt/restarted after user approval; `incometaxindia.gov.in` remains WAF-`403` to automated curl clients.

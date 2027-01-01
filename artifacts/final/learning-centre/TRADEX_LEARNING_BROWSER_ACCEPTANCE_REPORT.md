# TradeX Learning Academy — Browser Acceptance Report

**Historical Browser Run Date:** 2026-12-27 (against v1 curriculum: `20` tracks, `49` modules, `76` lessons, `152` quiz questions, `156` sources)
**Current Curriculum on Branch (2027-01-01, v2):** `20` tracks, `49` modules, `76` lessons, `168` quiz questions, `157` sources.
**Note:** No new Chrome browser run has been executed after the 2027-01-01 backend/curriculum updates because Docker container rebuild was intentionally deferred pending approval.

## Historical Functional Results (2026-12-27) — 6 / 6 PASS

| Step | Flow | Result | Notes |
|---|---|---|---|
| 1 | Registration (`/register`) | **PASS** | 6-step onboarding, skipped optional financial profile, default ₹50,00,000 |
| 2 | Academy Home (`/learning`) | **PASS** | Hero, progress bar, 20 Tracks, 76 Lessons, 152 Quiz Qs / 156 Sources (v1 at run time); search `"Taxation"` filters cleanly |
| 3 | Track Detail (`/learning/track/personal-finance`) | **PASS** | Grouped modules (`Money & Budgeting`, `Debt & Interest`, `Goal Planning`), `Take Track Assessment Exam` button |
| 4 | Lesson, Quiz, Bookmark, Complete & Reload (`/learning/lesson/pf-understanding-money`) | **PASS** | Zero raw Markdown markers; quiz answers hidden pre-submission; `2/2 (100%) Passed!` with explanations; `Saved` and `Completed ✓` persist across full reload |
| 5 | Simulator Deep-Link (`/settings`) | **PASS** | `"Open Settings & Profile →"` navigates cleanly to `/settings` (Track 1 Lesson 1 profile/capital exercise) |
| 6 | Responsive Viewports (`1440×900`, `768×1024`, `390×844`) | **PASS** | Tablet `768×1024` overflow found on initial run, fixed (`grid-cols-2 sm:grid-cols-3 lg:grid-cols-5`, `w-full lg:w-56`, `grid-cols-1 lg:grid-cols-2 xl:grid-cols-3`, `min-w-0`), rebuilt & re-verified **PASS** |

## Console & Network Health (2026-12-27)
- **Console errors:** `0`
- **Failed network requests (HTTP >= 400):** `0`

## Screenshots
- Lesson reload persistence: `/Users/mohithrajs/.gemini/antigravity/brain/4461d1f7-553d-46f0-80d6-876a393a1560/.system_generated/steps/126/media_0.png`
- Desktop `1440×900`: `/Users/mohithrajs/.gemini/antigravity/brain/4461d1f7-553d-46f0-80d6-876a393a1560/.system_generated/steps/144/media_0.png`
- Tablet `768×1024` (after fix): `/Users/mohithrajs/.gemini/antigravity/brain/4461d1f7-553d-46f0-80d6-876a393a1560/.system_generated/steps/186/media_0.png`
- Mobile `390×844`: `/Users/mohithrajs/.gemini/antigravity/brain/4461d1f7-553d-46f0-80d6-876a393a1560/.system_generated/steps/156/media_0.png`

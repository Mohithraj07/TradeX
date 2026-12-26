# TradeX v1.1.0 — Real Chrome Browser Acceptance Report

**URL**: `http://localhost:3001`  
**Test Account**: `V11 QA User` (`v11_qa_u1@tradex.local`, Account `TX-1CBD746E`) — *password omitted*

| # | Check | Status | Notes |
|---|---|---|---|
| 1 | `/login` redesigned 2-col dark fintech layout + decorative SVG | `PASS` | Clean layout, no fake live prices |
| 2 | `/login` Show/Hide password & Forgot Password info panel | `PASS` | Toggled cleanly; zero-cost info displayed |
| 3 | Step 1 (Personal Information) | `PASS` | Filled & validated |
| 4 | Step 2 (Trading Experience) | `PASS` | Markets, styles, goals rendered |
| 5 | Step 3 (Optional Financial Profile + `Skip This Step`) | `PASS` | Privacy notice visible; skipped cleanly |
| 6 | Step 4 (`₹10,00,000` preset chip) | `PASS` | Input updated to `1000000` |
| 7 | Step 5 (Learning Preferences) | `PASS` | Methods & goals rendered |
| 8 | Step 6 (Security & Confirmation) | `PASS` *(UX fix applied)* | Created `POST /api/v1/auth/register` → `201`. Fixed minor premature password alert on Step 5→6 transition by adding distinct React `key`s (`next-step-btn` / `submit-reg-btn`). |
| 9 | Dashboard redirect (`₹10,00,000.00`) | `PASS` | `TX-1CBD746E`, Equity & Available `₹10,00,000.00` |
| 10 | Settings (`/settings`) Profile & Preferences | `PASS` | `Onboarding: Completed`, `Optional Financial Profile: Skipped / Not provided` |
| 11 | Mobile `390×844` on `/login` & `/register` | `PASS` | Single-column, zero horizontal overflow |
| 12 | Console errors & HTTP 4xx/5xx | `PASS` | **0 console errors**, **0 HTTP 4xx/5xx** |

## Screenshots
- `/login` (desktop): `/Users/mohithrajs/.gemini/antigravity/brain/6a34c1bb-c0d9-4ba6-a425-d30b55667dcf/.system_generated/steps/18/media_0.png`
- `/register` Step 3 (Optional Financial): `/Users/mohithrajs/.gemini/antigravity/brain/6a34c1bb-c0d9-4ba6-a425-d30b55667dcf/.system_generated/steps/60/media_0.png`
- `/register` Step 6 (Review Summary): `/Users/mohithrajs/.gemini/antigravity/brain/6a34c1bb-c0d9-4ba6-a425-d30b55667dcf/.system_generated/steps/90/media_0.png`
- Dashboard (`₹10,00,000.00`): `/Users/mohithrajs/.gemini/antigravity/brain/6a34c1bb-c0d9-4ba6-a425-d30b55667dcf/.system_generated/steps/102/media_0.png`
- Mobile `/login` (`390×844`): `/Users/mohithrajs/.gemini/antigravity/brain/6a34c1bb-c0d9-4ba6-a425-d30b55667dcf/.system_generated/steps/123/media_0.png`
- Mobile `/register` (`390×844`): `/Users/mohithrajs/.gemini/antigravity/brain/6a34c1bb-c0d9-4ba6-a425-d30b55667dcf/.system_generated/steps/132/media_0.png`

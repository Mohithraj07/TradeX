# TradeX — Final Real-Browser End-to-End Acceptance Report

**Date**: 2026-12-25  
**Application URL**: `http://localhost:3001`  
**Backend URL**: `http://localhost:8081`  
**Swagger UI**: `http://localhost:8081/swagger-ui/index.html`  
**Browser Test Account**: `QA Alice` (`qa_alice_br2@tradex.local`, Account `TX-E34CE9DA`) — *password omitted*

---

## 1. Overall Acceptance Verdict

**PASS — Ready for local multi-user paper trading & financial learning.**

- **P0 Defect Discovered & Fixed**: `GET /api/v1/instruments` returned HTTP `500` on PostgreSQL (`ERROR: function upper(bytea) does not exist` from untyped `NULL` JPQL params). Fixed with null-safe filtering in `InstrumentController.java`, rebuilt container, and verified returning HTTP `200` with all **32 instruments**.
- **FX Live Refresh Fixed**: Added `@PostConstruct` + `@Scheduled` to `CurrencyConversionService.refreshUsdInrFromFrankfurter()`. Verified live `USD/INR: 92.89` (`source=FRANKFURTER_ECB`, `freshness=LIVE`).
- **UI/UX Fixes Applied**: Fixed truncated CRYPTO clock (`24/7 UTC`), empty `Est. Value ()` parens, `"Completed ✓"` state on Learning Centre, accessible `id`/`name`/`htmlFor`/`autoComplete` on LoginPage, and added responsive **mobile hamburger drawer** (`390x844`).
- **Zero Console Errors & Zero HTTP 4xx/5xx** across all 44 requests in the post-fix Chrome retest.
- **SafeRoute Containers**: Completely untouched and healthy throughout.

---

## 2. Full Real-Browser E2E Results (Chrome)

| # | Workflow / Page | Status | Key Verified Evidence |
|---|---|---|---|
| 1 | Unauthenticated `/` → redirect `/login` | `PASS` | Redirects cleanly when logged out |
| 2 | Register `qa_alice_br2` | `PASS` | `POST /api/v1/auth/register` → `201`, Account `TX-E34CE9DA`, `₹50,00,000.00` |
| 3 | Dashboard widgets & notices | `PASS` | Equity `₹50,00,000.00`, 5 Top Gainers (`TSLA`, `INFY`, `GOOGL`, `RELIANCE`, `MSFT`), 5 Top Losers (`SOL`, `XRP`, `ETH`, `BTC`, `BNB`), CRYPTO `OPEN 24/7 UTC`, `PAPER TRADING ONLY` badge |
| 4 | Refresh persistence | `PASS` | Remained logged in after reload |
| 5 | Markets (`/markets`) filters & search | `PASS` | All 32 instruments loaded with `SIMULATED`/`LIVE` badges; `CRYPTO` filter & `"RELIANCE"` search (`NSE` + `BSE`) verified |
| 6 | Trading Terminal (`RELIANCE NSE`): chart + indicators | `PASS` | Candlestick chart rendered; `SMA 20` & `EMA 12` toggled cleanly |
| 7 | `MARKET BUY RELIANCE` qty `5` | `PASS` | `ORD-B92EE111` `FILLED` @ `₹1,319.36` — Cash `₹49,93,395.40` |
| 8 | `MARKET SELL RELIANCE` qty `2` | `PASS` | `ORD-E8B6D9E9` `FILLED` @ `₹1,316.28` — Cash `₹49,96,025.22`, Holdings qty `3` |
| 9 | `LIMIT BUY RELIANCE` qty `2` @ `₹1,000` → `Cancel` | `PASS` | `ORD-FF4D154D` `OPEN` (cash dropped to `₹49,94,022.85`) → `CANCELLED` (released back to `₹49,96,025.22`) |
| 10 | Holdings (`/holdings`) | `PASS` | `Total Equity ₹49,99,978.86`, `Invested ₹3,958.07`, `Unrealized P&L -₹4.43 (-0.11%)`, `Realized P&L -₹8.89`, `Qty 3`, `SIMULATED` |
| 11 | Watchlists (`/watchlists`) | `PASS` | Created `QA Bluechips`, added `RELIANCE (NSE)` |
| 12 | Market Heatmap (`/heatmap`) | `PASS` | 26 tiles rendered; `CRYPTO` filter rendered 5 tiles |
| 13 | Risk Calculator (`/risk-calculator`) | `PASS` | Qty `1250`, R:R `1 : 2.5`, Max Risk `₹50,000.00`, Est. Charges `₹1,905.94` |
| 14 | Replay Simulator (`/simulation`) | `PASS` | Started `21/120`, stepped to `23/120`, `BUY @ Close` qty `1` updated position to `1` |
| 15 | Coach, Analytics, Journal, News, Calendar, Learning, Settings | `PASS` | All 7 pages `200 OK`; Journal entry saved; Calendar shows `UNAVAILABLE`; Learning `Mark Complete` saved (`200 OK`) |
| 16 | Logout & direct `/holdings` guard | `PASS` | Redirected cleanly to `/login` |
| 17 | Login wrong password → valid password | `PASS` | Wrong password showed `"Invalid credentials"` (`401`); valid password opened Dashboard |
| 18 | Mobile `390x844` drawer & restore `1440x900` | `PASS` | Hamburger button opens slide-over drawer with all 16 routes; no horizontal overflow |

---

## 3. Automated & Live API Totals

- **Live PostgreSQL-backed API / Ledger / Security checks**: **`22 / 22 PASS`** (including cross-user `403` watchlist IDOR, `404` order/simulation isolation, `6/6` balanced ledger groups, refresh-token rotation, account reset cleanup)
- **Backend integration tests (`mvn -o test`)**: **`13 / 13 PASS`**
- **Frontend unit/component tests (`npm test`)**: **`9 / 9 PASS`**
- **Frontend production build (`npm run build`)**: **`PASS`**

---

## 4. Saved Screenshots & Recording

- **Trading Terminal (`RELIANCE` chart + `SMA 20` & `EMA 12`)**: `/Users/mohithrajs/.gemini/antigravity/brain/40156ed8-873a-4bcd-be1e-82e804317adb/.system_generated/steps/301/media_0.png`
- **Holdings (`RELIANCE` qty `3` & P&L)**: `/Users/mohithrajs/.gemini/antigravity/brain/40156ed8-873a-4bcd-be1e-82e804317adb/.system_generated/steps/349/media_0.png`
- **Mobile Navigation Drawer (`390x844`)**: `/Users/mohithrajs/.gemini/antigravity/brain/40156ed8-873a-4bcd-be1e-82e804317adb/.system_generated/steps/363/media_0.png`
- **Login (Initial)**: `/Users/mohithrajs/.gemini/antigravity/brain/40156ed8-873a-4bcd-be1e-82e804317adb/.system_generated/steps/39/media_0.png`
- **Dashboard (Initial)**: `/Users/mohithrajs/.gemini/antigravity/brain/40156ed8-873a-4bcd-be1e-82e804317adb/.system_generated/steps/54/media_0.png`
- **Session Recording**: `/Users/mohithrajs/.gemini/antigravity/brain/40156ed8-873a-4bcd-be1e-82e804317adb/recording.mp4`

---

## 5. Minor Remaining Polish Items (Non-Blocking)

1. Learning Centre renders raw Markdown markers (`##`, `**`, `>`) instead of formatted HTML.
2. Crypto 24h % changes compare live Coinbase spot prices against static initial seed reference prices (seed `previous_close` should align on initial Coinbase fetch).
3. Minor Chromium a11y warnings on secondary forms (missing `id`/`name`/`htmlFor`).

---

## 6. Start / Stop Commands

```bash
./scripts/start.sh   # PostgreSQL 5435:5432, Redis 6381:6379, Backend 8081, Frontend 3001
./scripts/stop.sh    # Preserves all volumes and never touches SafeRoute
```

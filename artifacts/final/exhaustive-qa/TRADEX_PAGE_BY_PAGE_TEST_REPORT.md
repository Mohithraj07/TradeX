# TradeX — Page-by-Page Test Report

| Route | Page | Status | Evidence / Notes |
|---|---|---|---|
| `/login` | LoginPage | `PASS` | Wrong password `401` message, valid login redirect, accessible labels |
| `/register` | RegisterPage | `PASS` | Creates independent `₹50,00,000` paper account, `409` duplicate rejected |
| `/` | DashboardPage | `PASS` *(768px clip)* | Equity, Cash, Reserved, Gainers/Losers, `OPEN 24/7 UTC`, `Open Trading Terminal` link, no fabricated `₹0.00` on error |
| `/markets` | MarketsPage | `PASS` | All 32 instruments, `ALL/NSE/BSE/NASDAQ/NYSE/CRYPTO` filters, search + clear, `SIMULATED`/`LIVE` badges |
| `/trading` | TradingTerminalPage | `PASS` | Chart + `SMA 20`/`EMA 12`, `BUY`/`SELL` toggle, `MARKET`/`LIMIT`/`STOP_LOSS`/`STOP_LIMIT` conditional inputs, `idempotencyKey`, Orders/Holdings tabs, `searchbox` a11y (`0 console messages`) |
| `/orders` | OrdersPage | `PASS` | Order history, status badges, `Cancel` action releases reservation |
| `/holdings` | HoldingsPage | `PASS` | Multi-currency valuation, avg buy, unrealized/realized P&L, `SIMULATED`/`LIVE` badges |
| `/watchlists` | WatchlistsPage | `PASS` | Create, duplicate-safe add, delete (`QA Temp List`), minor missing `aria-label` on trash icon |
| `/heatmap` | HeatmapPage | `PASS` | 26 tiles, `CRYPTO` filter shows 5 live tiles |
| `/simulation` | SimulationPage | `PASS` | Persistent PostgreSQL sessions, bar step (`21→23/120`), `BUY @ Close`, no look-ahead bias |
| `/risk-calculator` | RiskCalculatorPage | `PASS` | `NSE` (`₹1,905.94`) & `NASDAQ` (`₹44.98`) charge calculations; minor `₹` symbol quirk on USD |
| `/coach` | CoachPage | `PASS` | Rule-based insights & disclaimer |
| `/analytics` | AnalyticsPage | `PASS` | Win rate, profit factor, charges, totals |
| `/journal` | JournalPage | `PASS` | Create/edit/delete isolated per user |
| `/news` | NewsPage | `PASS` | Educational attribution & notice |
| `/calendar` | CalendarPage | `PASS` | Explicit `UNAVAILABLE` markers for unverified values |
| `/learning` | LearningPage | `PASS` | Formatted HTML Markdown verified across 4+ lessons, `Completed ✓` state |
| `/settings` | SettingsPage | `PASS` | Unconfirmed reset returns `400` `"Account reset requires explicit confirmation"` |
| Shell | AppShell (Theme Toggle) | **`FAIL`** | `Light`/`Dark` button flips text but UI stays hardcoded dark (`DEF-001`) |

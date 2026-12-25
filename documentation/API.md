# TradeX REST API Reference (`/api/v1`)

Interactive OpenAPI/Swagger UI is available at `http://localhost:8081/swagger-ui.html`.

| Group | Method & Path | Description |
|---|---|---|
| Auth | `POST /auth/register` | Create user + ₹50,00,000 paper account |
| Auth | `POST /auth/login` | Issue JWT access & refresh tokens |
| Auth | `POST /auth/refresh` | Rotate refresh token |
| Auth | `POST /auth/logout` | Revoke refresh tokens |
| Account | `GET /account` | Paper account details |
| Account | `GET /account/balance` | Available & reserved cash |
| Account | `POST /account/reset` | Confirmed reset (preserves ledger) |
| Account | `GET /account/ledger` | Paginated double-entry ledger |
| Markets | `GET /markets/status` | Timezone-aware exchange sessions |
| Markets | `GET /markets/indices` | Benchmark index quotes |
| Instruments | `GET /instruments` | Search & filter instruments |
| Market Data | `GET /market/candles/{symbol}` | OHLCV candles + technical indicators |
| Market Data | `GET /market/depth/{symbol}` | Educational simulated 5-level depth |
| Market Data | `GET /market/heatmap` | Heatmap performance tiles |
| Orders | `POST /orders` | Place BUY/SELL paper order |
| Orders | `GET /orders` | List user's orders |
| Orders | `PUT /orders/{id}/modify` | Modify OPEN/TRIGGER_PENDING order |
| Orders | `POST /orders/{id}/cancel` | Cancel order & release reservation |
| Portfolio | `GET /portfolio` | Portfolio KPI summary (INR) |
| Portfolio | `GET /portfolio/holdings` | Multi-currency holdings |
| Watchlists | `GET/POST/PUT/DELETE /watchlists` | Custom user watchlists |
| Risk | `POST /risk/calculate` | Position sizing & R:R calculator |
| Analytics | `GET /analytics/performance` | Win rate, profit factor, charges |
| Analytics | `GET /analytics/coach` | Rule-based Performance Coach |
| Simulation | `POST /simulation/sessions` | Start historical bar-by-bar replay |
| Journal | `GET/POST/PUT/DELETE /journal` | Private trading journal |
| Learning | `GET /learning/modules` | Educational modules & progress |
| Research | `GET /news`, `GET /calendar` | News & economic calendar |

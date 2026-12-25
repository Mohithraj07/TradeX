# TradeX

**Multi-User, Multi-Market, Real-Time Paper Trading & Financial Learning Platform**

> **Strict Paper Trading Only** — Zero real money, zero brokerage connections, zero paid APIs or services required.

## Highlights

- **Multi-User Isolation**: Independent virtual paper accounts (default **₹50,00,000** INR, configurable on signup or reset) protected with BCrypt, JWT access + hashed refresh tokens, and strict server-side ownership checks.
- **Double-Entry Immutable Ledger**: All cash movements, buy/sell executions, charges, and account resets are recorded as balanced `DEBIT`/`CREDIT` entries using exact Java `BigDecimal` / PostgreSQL `NUMERIC`.
- **Multi-Market Coverage**: NSE, BSE, NASDAQ, NYSE, and Cryptocurrency (`BTC`, `ETH`, `SOL`, `BNB`, `XRP`) plus benchmark indices (`NIFTY50`, `BANKNIFTY`, `SENSEX`, `SPX`, `IXIC`, `DJI`).
- **Free-Only Data Strategy**:
  - Crypto: Free public Coinbase spot API (`LIVE`) with automatic fallback.
  - FX: Free Frankfurter ECB API (`LIVE`) with cached baseline fallback.
  - Equities/Indices: Clearly tagged `SIMULATED` mode when free authorized real-time exchange feeds are unavailable. Never fabricates live market quotes.
- **5-Area Trading Terminal**: Watchlist + search, **TradingView Lightweight Charts** candlesticks with SMA/EMA overlays, Buy/Sell order panel (`MARKET`, `LIMIT`, `STOP_LOSS`, `STOP_LIMIT`), and live Orders/Holdings tables.
- **Integrated Learning Suite**:
  - Historical Bar-by-Bar Replay Simulator (prevents look-ahead bias)
  - Advanced Risk & Position Sizing Calculator
  - Rule-Based Performance Coach (zero paid AI APIs)
  - Interactive Market Heatmap
  - Economic Calendar (with honest `UNAVAILABLE` markers for unverified values)
  - Private Trading Journal & Financial Learning Centre

## Quick Start (Docker Compose)

```bash
cp .env.example .env
./scripts/start.sh
# Or directly:
docker compose --env-file .env -f infrastructure/docker-compose.yml up -d
```

Local ports:
- **Frontend**: `http://localhost:3001` (container `80`)
- **Backend API**: `http://localhost:8081` (container `8081`)
- **Swagger / OpenAPI**: `http://localhost:8081/swagger-ui.html`
- **PostgreSQL**: `localhost:5435` (internal `5432`)
- **Redis**: `localhost:6381` (internal `6379`)

## Manual Local Development

### Backend (Java 21 + Maven)
```bash
cd backend
mvn test
mvn spring-boot:run
```

### Frontend (Node 20+ + Vite)
```bash
cd frontend
npm install
npm run dev
```

## Architecture & Docs
- [Architecture](documentation/ARCHITECTURE.md)
- [API Reference](documentation/API.md)
- [Market Data Providers](documentation/MARKET_DATA.md)
- [Security](documentation/SECURITY.md)
- [Development Progress](DEVELOPMENT_PROGRESS.md)
- [Changelog](CHANGELOG.md)

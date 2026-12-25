# TradeX v1.0.7 — Market Data Disclosure

TradeX uses **free and legally accessible resources only**. Every quote carries an explicit freshness badge.

| Market / Data | Source | Badge | Disclosure |
|---|---|---|---|
| **NSE & BSE Equities / Indices** | Local Simulation Engine | `SIMULATED` | Not real-time exchange quotes. Licensed real-time NSE/BSE feeds require paid subscriptions. |
| **NASDAQ & NYSE Equities / Indices** | Local Simulation Engine | `SIMULATED` | Not real-time exchange SIP quotes. |
| **Cryptocurrency Spot** (`BTC`, `ETH`, `SOL`, `BNB`, `XRP`) | Coinbase Public Spot API | `LIVE` (fallback `SIMULATED`) | Free public API, no key required. Falls back safely when offline or rate-limited. |
| **Foreign Exchange (`USD/INR`, `INR/USD`)** | Frankfurter / ECB (`api.frankfurter.dev/v1`) | `DAILY_REFERENCE` | Published once daily by the European Central Bank — not a continuous tick-by-tick FX feed. |
| **Market Depth (5-Level)** | Educational Generator | `SIMULATED_EDUCATIONAL_DEPTH` | Simulated order book for learning bid/ask mechanics. |
| **Economic Calendar** | Public Schedule | `UNAVAILABLE` | Unverified actual/forecast/previous values are explicitly marked `UNAVAILABLE`. |

**Never use TradeX simulated or educational data to make real-money investment decisions.**

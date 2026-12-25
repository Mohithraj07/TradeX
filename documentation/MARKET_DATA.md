# Market Data Provider Coverage & Zero-Cost Policy

| Asset / Market | Provider | Mode | Notes |
|---|---|---|---|
| Crypto (`BTC`, `ETH`, `SOL`, `BNB`, `XRP`) | Coinbase Public Spot API | `LIVE` / `SIMULATED` fallback | Free, no API key or card required |
| FX (`USD/INR`, `INR/USD`) | Frankfurter (ECB) | `LIVE` / `SIMULATED_BASELINE` | Free, no API key required |
| NSE / BSE Equities & Indices | Local Simulation Engine | `SIMULATED` | No free real-time authorized exchange feed |
| NASDAQ / NYSE Equities & Indices | Local Simulation Engine | `SIMULATED` | No free full real-time SIP feed |

TradeX **never** labels simulated or stale data as `LIVE`. Every quote and UI badge explicitly shows its data freshness mode.

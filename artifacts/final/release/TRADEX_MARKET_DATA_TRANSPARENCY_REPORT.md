# TradeX v1.0.7 — Market Data Transparency Report

| Market / Asset | Source | Label | Notes |
|---|---|---|---|
| Crypto (`BTC`, `ETH`, `SOL`, `BNB`, `XRP`) | `COINBASE_PUBLIC_SPOT` | `LIVE` | Free public spot API. **Known caveat**: pre-existing `BTC` row in live DB retains pre-fix `previous_close`, showing `-48.841%` until anchored to a real 24h reference. |
| FX (`USD/INR`, `INR/USD`) | `FRANKFURTER_ECB` (`api.frankfurter.dev/v1`) | `DAILY_REFERENCE` | ECB reference rate (`92.89`), refreshed via `@PostConstruct` + `@Scheduled` (not continuous tick feed). |
| Equities & Indices (`NSE`, `BSE`, `NASDAQ`, `NYSE`) | `SIMULATED_ENGINE` | `SIMULATED` | No free authorized real-time exchange L1/L2 feed; never labelled `LIVE`. |
| Economic Calendar actual/forecast | Public schedule stub | `UNAVAILABLE` | No unverified figures fabricated. |
| Market Depth (5-level book) | Educational generator | `SIMULATED_EDUCATIONAL_DEPTH` | Clearly labelled educational simulation. |

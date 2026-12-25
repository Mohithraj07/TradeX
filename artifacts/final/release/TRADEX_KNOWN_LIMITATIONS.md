# TradeX v1.0.7 — Known Limitations

1. **Free-Only Equity Feeds**: Real-time `NSE`, `BSE`, `NASDAQ`, and `NYSE` quotes require paid exchange licenses and run in clearly badged `SIMULATED` mode.
2. **Pre-Fix Crypto `previous_close` Row**: Existing `BTC` row in the running PostgreSQL database retains its original seed `previous_close` (`chg%: -48.841%`) until refreshed by a genuine 24-hour historical reference price.
3. **Economic Calendar Data**: Actual/forecast figures show `UNAVAILABLE` unless integrated with a verified free public release feed.
4. **Forgot-Password Email**: Stubbed for local mode (no paid email/SMS gateway).
5. **Local Dev Security Defaults**: Default `.env.example` / `application.yml` secrets and HTTP localhost URLs must be replaced with strong secrets and TLS before any public internet exposure.
6. **Chrome `evaluate_script` Permission**: Direct `localStorage` token-tamper test inside Chrome was permission-blocked in the audit environment (covered by Vitest regression tests).

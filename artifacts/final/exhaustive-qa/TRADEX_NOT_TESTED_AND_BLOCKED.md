# TradeX — Not Tested & Blocked Items

1. **Direct `localStorage` token tampering inside Chrome DevTools**: **`BLOCKED`** — `chrome_devtools/evaluate_script` is denied by user-configured tool permission. *Mitigation*: Single-flight refresh, concurrent `401` coalescing, and expired-refresh cleanup/no-loop behavior are all verified via automated Vitest regression tests (`14/14 PASS`).
2. **Real-time NSE / BSE / NASDAQ / NYSE L1/L2 exchange feeds**: **`NOT APPLICABLE` (Free-Only Constraint)** — Require paid commercial exchange licenses; transparently labelled `SIMULATED`.
3. **Destructive account reset against pre-existing user data**: Intentionally skipped on real/persistent QA accounts; verified safely via isolated disposable test accounts in both backend integration tests and live API sweep (`API-059`, `API-060`).
4. **Live Redis outage & PostgreSQL container shutdown chaos testing**: Not executed against running shared Docker stack to preserve stability and data integrity.

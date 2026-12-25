# TradeX v1.0.7 — Release Checklist

- [x] Backend tests passing (`15 / 15`)
- [x] Frontend tests passing (`18 / 18`)
- [x] Production frontend build passing (`tsc -b && vite build`)
- [x] Docker Compose health verified (`postgres:5435`, `redis:6381`, `backend:8081`, `frontend:3001`)
- [x] Flyway `V1` + `V2` validated and applied on PostgreSQL 16.16
- [x] Live SQL ledger reconciliation passing (`44` entries, `22` groups, `0` unbalanced)
- [x] Multi-user isolation & IDOR checks passing
- [x] Rate limiting (`429`) verified
- [x] Single-flight JWT refresh & safe `/login` redirect verified
- [x] All 4 exhaustive QA defects (`DEF-001`–`DEF-004`) fixed and retested in Chrome
- [x] No secrets committed to Git
- [x] Women’s SafeRoute infrastructure untouched
- [ ] Replace local dev secrets + enable TLS (required only before public internet hosting)
- [ ] Re-anchor existing live DB crypto `previous_close` rows to genuine 24h reference prices (optional data cleanup)

# TradeX — Security & Multi-User Isolation Report

| Check | Status | Actual Result |
|---|---|---|
| Unauthenticated `GET /api/v1/account` | `PASS` | `401 Unauthorized` JSON |
| Invalid password login | `PASS` | `401 Unauthorized` `"Invalid credentials"` |
| Duplicate email/username registration | `PASS` | `409 Conflict` |
| Cross-user order cancel | `PASS` | `404 Not Found` |
| Cross-user watchlist item delete (IDOR) | `PASS` | `403` / `404` rejected |
| Cross-user journal delete | `PASS` | `404 Not Found` |
| Cross-user simulation session read | `PASS` | `404 Not Found` |
| Refresh-token rotation | `PASS` | New token issued; reused old token returns `401` |
| Auth rate limiting (`RateLimitFilter`) | `PASS` | `429 Too Many Requests` verified in integration test |
| Single-flight frontend JWT refresh | `PASS` | Verified in Vitest (`14/14`): coalesces concurrent `401`s to 1 refresh, no infinite loop |
| Safe Markdown rendering (`LearningPage`) | `PASS` | Zero `dangerouslySetInnerHTML` (XSS-safe React elements) |
| Hardcoded external secrets scan | `PASS` | None found |
| Paper-trading-only enforcement | `PASS` | Zero broker SDK or real-money pathways |

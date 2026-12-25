# TradeX v1.0.7 — Security Audit Summary

- **Passwords**: BCrypt (strength 10); zero plaintext storage or logging.
- **JWT & Sessions**: HS256 stateless access tokens, SHA-256 hashed refresh tokens with rotation (old tokens rejected `401`), single-flight frontend refresh (`inFlightRefresh`), clean logout & `/login` redirect on failure.
- **Rate Limiting**: Zero-dependency `RateLimitFilter` (`30/min` auth login/register, `120/min` `POST /orders`, returns HTTP `429`).
- **Tenant Isolation & IDOR**: Verified across accounts, orders (`404`), watchlists (`403`/`404`), journal (`404`), and simulation sessions (`404`).
- **Source Hygiene**:
  - `.env` is gitignored — `NO_SECRETS_TRACKED_IN_GIT`.
  - Zero `dangerouslySetInnerHTML` usages.
  - Zero secret/token logging in application code.
- **Production Hardening Note**: Supply a unique ≥32-char `TRADEX_JWT_SECRET`, non-default `POSTGRES_PASSWORD`, strict `TRADEX_CORS_ALLOWED_ORIGINS`, and HTTPS termination before any non-local deployment.

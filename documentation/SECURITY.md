# Security & Tenant Isolation

- **Passwords**: Hashed with BCrypt (strength 10). Plaintext passwords are never logged or stored.
- **Authentication**: Stateless JWT access tokens (`HS256`) + SHA-256 hashed refresh tokens stored in PostgreSQL.
- **Tenant Isolation**: Every user-owned query scopes by `SecurityUtils.currentUserId()`. Cross-user order cancellation/viewing returns `404`/`403` and is covered by automated tests.
- **Concurrency Safety**: `PESSIMISTIC_WRITE` row locks on `trading_accounts` prevent race-condition double spending.
- **Idempotency**: Optional `idempotencyKey` per user prevents duplicate order fills on network retries.
- **Paper Only**: There is zero broker SDK or real-money order execution pathway anywhere in the codebase.

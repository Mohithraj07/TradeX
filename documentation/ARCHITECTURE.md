# TradeX System Architecture

```mermaid
flowchart TD
    UI["React 19 + TypeScript + Lightweight Charts"]
    UI -->|REST /api/v1 + JWT| API["Spring Boot 3.4.3 Modular Monolith"]
    UI -->|WebSocket /ws STOMP| API

    API --> AUTH["Auth & Security (JWT + BCrypt)"]
    API --> ACC["Accounts & Double-Entry Ledger"]
    API --> MKT["Market Data Engine & FX"]
    API --> ORD["Orders & Execution Engine"]
    API --> PORT["Portfolio & Analytics"]
    API --> LEARN["Learning, Replay, Risk, Journal"]

    MKT --> CB["Coinbase Public API (Free)"]
    MKT --> FX["Frankfurter ECB API (Free)"]
    MKT --> SIM["Simulated Fallback Engine"]

    ACC --> PG[("PostgreSQL 16")]
    ORD --> PG
    PORT --> PG
    MKT --> REDIS[("Redis 7 Cache (Optional)")]
```

## Architectural Principles

1. **Modular Monolith**: Clean package boundaries under `com.tradex.*` without unnecessary microservice overhead (Apple Silicon friendly).
2. **Database as Source of Truth**: PostgreSQL stores all orders, trades, holdings, and immutable ledger records. Redis/WebSocket outages never corrupt financial state.
3. **Exact Decimal Arithmetic**: Every price, quantity, charge, FX rate, and balance uses Java `BigDecimal` / PostgreSQL `NUMERIC`.
4. **Zero-Cost Fallback**: External free APIs degrade gracefully to clearly tagged `SIMULATED` data.

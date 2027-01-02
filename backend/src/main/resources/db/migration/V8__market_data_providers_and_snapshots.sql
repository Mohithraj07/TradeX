-- TradeX v1.3.0 Phase 1 — Market Data Infrastructure
-- Strictly additive migration. Preserves all existing users, balances, orders, holdings, trades, ledger, and learning data.

CREATE TABLE IF NOT EXISTS market_data_providers (
    id                    UUID PRIMARY KEY,
    code                  VARCHAR(40)  NOT NULL UNIQUE,
    display_name          VARCHAR(80)  NOT NULL,
    category              VARCHAR(32)  NOT NULL, -- CRYPTO_SPOT, FX_REFERENCE, EQUITY_SIMULATED, DEPTH_SIMULATED
    asset_classes         VARCHAR(120) NOT NULL, -- comma-separated: CRYPTO, FX, EQUITY, INDEX
    supported_exchanges   VARCHAR(120) NOT NULL, -- comma-separated: CRYPTO, NSE, BSE, NASDAQ, NYSE
    data_classification   VARCHAR(24)  NOT NULL, -- LIVE, DELAYED, HISTORICAL, SIMULATED
    enabled               BOOLEAN      NOT NULL DEFAULT TRUE,
    health_status         VARCHAR(24)  NOT NULL DEFAULT 'UNKNOWN', -- HEALTHY, DEGRADED, UNAVAILABLE, DISABLED, UNKNOWN
    consecutive_failures  INTEGER      NOT NULL DEFAULT 0,
    last_success_at       TIMESTAMPTZ,
    last_failure_at       TIMESTAMPTZ,
    backoff_until         TIMESTAMPTZ,
    last_error_summary    VARCHAR(255),
    rate_limit_note       VARCHAR(160),
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_mdp_classification CHECK (data_classification IN ('LIVE', 'DELAYED', 'HISTORICAL', 'SIMULATED')),
    CONSTRAINT chk_mdp_health CHECK (health_status IN ('HEALTHY', 'DEGRADED', 'UNAVAILABLE', 'DISABLED', 'UNKNOWN'))
);

CREATE INDEX IF NOT EXISTS idx_mdp_enabled_health ON market_data_providers (enabled, health_status);

INSERT INTO market_data_providers (
    id, code, display_name, category, asset_classes, supported_exchanges,
    data_classification, enabled, health_status, rate_limit_note
) VALUES
    ('b1000000-0000-0000-0000-000000000001', 'COINBASE_PUBLIC_SPOT', 'Coinbase Public Spot', 'CRYPTO_SPOT',
     'CRYPTO', 'CRYPTO', 'LIVE', TRUE, 'UNKNOWN', 'Free public REST API; poll interval 15-20s with backoff.'),
    ('b1000000-0000-0000-0000-000000000002', 'FRANKFURTER_ECB', 'Frankfurter ECB FX', 'FX_REFERENCE',
     'FX', 'GLOBAL_FX', 'HISTORICAL', TRUE, 'UNKNOWN', 'Free ECB daily reference rates; poll interval 1h.'),
    ('b1000000-0000-0000-0000-000000000003', 'SIMULATED_ENGINE', 'TradeX Simulated Equity Feed', 'EQUITY_SIMULATED',
     'EQUITY,INDEX', 'NSE,BSE,NASDAQ,NYSE', 'SIMULATED', TRUE, 'UNKNOWN', 'Local synthetic random-walk simulator; not real exchange data.'),
    ('b1000000-0000-0000-0000-000000000004', 'SIMULATED_DEPTH', 'TradeX Synthetic L2 Depth', 'DEPTH_SIMULATED',
     'EQUITY,CRYPTO', 'NSE,BSE,NASDAQ,NYSE,CRYPTO', 'SIMULATED', TRUE, 'UNKNOWN', 'Local deterministic 5-level synthetic order book.')
ON CONFLICT (code) DO NOTHING;

-- Additive extensions to existing daily_snapshots (UNIQUE(account_id, snapshot_date) already exists in V1)
ALTER TABLE daily_snapshots ADD COLUMN IF NOT EXISTS source_provider    VARCHAR(40);
ALTER TABLE daily_snapshots ADD COLUMN IF NOT EXISTS data_provenance    VARCHAR(24)    NOT NULL DEFAULT 'SIMULATED';
ALTER TABLE daily_snapshots ADD COLUMN IF NOT EXISTS daily_return_pct   NUMERIC(12, 6);
ALTER TABLE daily_snapshots ADD COLUMN IF NOT EXISTS cash_flow_inr      NUMERIC(20, 4) NOT NULL DEFAULT 0;
ALTER TABLE daily_snapshots ADD COLUMN IF NOT EXISTS benchmark_symbol   VARCHAR(32);
ALTER TABLE daily_snapshots ADD COLUMN IF NOT EXISTS benchmark_close    NUMERIC(20, 6);
ALTER TABLE daily_snapshots ADD COLUMN IF NOT EXISTS snapshot_timestamp TIMESTAMPTZ    NOT NULL DEFAULT NOW();

CREATE INDEX IF NOT EXISTS idx_daily_snapshots_user_date
    ON daily_snapshots (user_id, snapshot_date DESC);

-- =====================================================================
-- TradeX V9: Advanced Portfolio Analytics — Extend daily_snapshots
-- Additive migration only. Preserves all existing rows and constraints.
-- Forward corrective migrations should be used instead of destructive rollback.
-- =====================================================================

ALTER TABLE daily_snapshots
    ADD COLUMN IF NOT EXISTS reserved_cash       NUMERIC(20, 4) NOT NULL DEFAULT 0.0000,
    ADD COLUMN IF NOT EXISTS holdings_value      NUMERIC(20, 4) NOT NULL DEFAULT 0.0000,
    ADD COLUMN IF NOT EXISTS total_pnl           NUMERIC(20, 4) NOT NULL DEFAULT 0.0000,
    ADD COLUMN IF NOT EXISTS net_cashflow_inr    NUMERIC(20, 4) NOT NULL DEFAULT 0.0000,
    ADD COLUMN IF NOT EXISTS daily_return_pct    NUMERIC(12, 6),
    ADD COLUMN IF NOT EXISTS valuation_source    VARCHAR(64)    NOT NULL DEFAULT 'LIVE_MIXED',
    ADD COLUMN IF NOT EXISTS is_reconstructed    BOOLEAN        NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS missing_price_count INTEGER        NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    ADD COLUMN IF NOT EXISTS updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW();

CREATE INDEX IF NOT EXISTS idx_daily_snapshots_account_date
    ON daily_snapshots(account_id, snapshot_date DESC);

CREATE INDEX IF NOT EXISTS idx_daily_snapshots_user_date
    ON daily_snapshots(user_id, snapshot_date DESC);

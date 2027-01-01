-- TradeX v1.2.0 Phase 1 — Order Execution Reliability & Safety
-- Strictly additive migration. Preserves all existing users, balances, orders, holdings, ledger, and learning data.

ALTER TABLE orders ADD COLUMN IF NOT EXISTS version      BIGINT      NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS triggered_at TIMESTAMPTZ;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS expires_at   TIMESTAMPTZ;

ALTER TABLE risk_limits ADD COLUMN IF NOT EXISTS max_order_quantity NUMERIC(20, 8);
ALTER TABLE risk_limits ADD COLUMN IF NOT EXISTS max_open_positions INTEGER;

CREATE TABLE IF NOT EXISTS risk_audit_events (
    id             UUID PRIMARY KEY,
    user_id        UUID           NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    account_id     UUID           NOT NULL REFERENCES trading_accounts(id) ON DELETE CASCADE,
    order_id       UUID           REFERENCES orders(id) ON DELETE SET NULL,
    rule_code      VARCHAR(48)    NOT NULL,
    outcome        VARCHAR(16)    NOT NULL, -- ALLOW, REJECT, WARN
    measured_value NUMERIC(20, 4),
    limit_value    NUMERIC(20, 4),
    message        TEXT           NOT NULL,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_risk_audit_user ON risk_audit_events(user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS execution_dead_letters (
    id              UUID PRIMARY KEY,
    order_id        UUID        NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    attempt_count   INTEGER     NOT NULL DEFAULT 1,
    error_code      VARCHAR(64),
    error_message   TEXT        NOT NULL,
    last_attempt_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved        BOOLEAN     NOT NULL DEFAULT FALSE
);
CREATE INDEX IF NOT EXISTS idx_exec_dlq_order ON execution_dead_letters(order_id, resolved);

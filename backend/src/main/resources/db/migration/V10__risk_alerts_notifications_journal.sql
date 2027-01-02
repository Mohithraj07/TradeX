-- =====================================================================
-- TradeX V10: Risk Analytics, Price Alerts, Notifications & Journal Intel
-- Additive migration only. Preserves all existing data and constraints.
-- Forward corrective migrations should be used instead of destructive rollback.
-- =====================================================================

-- 1. PRICE ALERTS
CREATE TABLE IF NOT EXISTS price_alerts (
    id                  UUID           PRIMARY KEY,
    user_id             UUID           NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    instrument_id       UUID           NOT NULL REFERENCES instruments(id) ON DELETE CASCADE,
    symbol              VARCHAR(32)    NOT NULL,
    exchange_code       VARCHAR(16)    NOT NULL,
    alert_type          VARCHAR(32)    NOT NULL, -- PRICE_ABOVE, PRICE_BELOW, PERCENT_CHANGE_ABOVE, PERCENT_CHANGE_BELOW
    threshold_value     NUMERIC(20, 6) NOT NULL,
    trigger_mode        VARCHAR(16)    NOT NULL DEFAULT 'ONCE', -- ONCE, REPEAT_ON_RESET
    enabled             BOOLEAN        NOT NULL DEFAULT TRUE,
    triggered_once      BOOLEAN        NOT NULL DEFAULT FALSE,
    condition_met_last  BOOLEAN        NOT NULL DEFAULT FALSE,
    trigger_count       INTEGER        NOT NULL DEFAULT 0,
    expires_at          TIMESTAMPTZ,
    last_triggered_at   TIMESTAMPTZ,
    last_evaluated_at   TIMESTAMPTZ,
    last_observed_price NUMERIC(20, 6),
    last_data_source    VARCHAR(64),
    notes               VARCHAR(255),
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_alert_type CHECK (alert_type IN ('PRICE_ABOVE', 'PRICE_BELOW', 'PERCENT_CHANGE_ABOVE', 'PERCENT_CHANGE_BELOW')),
    CONSTRAINT chk_alert_trigger_mode CHECK (trigger_mode IN ('ONCE', 'REPEAT_ON_RESET')),
    CONSTRAINT chk_alert_trigger_count CHECK (trigger_count >= 0)
);
CREATE INDEX IF NOT EXISTS idx_price_alerts_user ON price_alerts(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_price_alerts_enabled ON price_alerts(enabled, instrument_id);

-- 2. ALERT EVENTS (authoritative PostgreSQL deduplication)
CREATE TABLE IF NOT EXISTS alert_events (
    id               UUID           PRIMARY KEY,
    alert_id         UUID           NOT NULL REFERENCES price_alerts(id) ON DELETE CASCADE,
    user_id          UUID           NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    symbol           VARCHAR(32)    NOT NULL,
    exchange_code    VARCHAR(16)    NOT NULL,
    alert_type       VARCHAR(32)    NOT NULL,
    threshold_value  NUMERIC(20, 6) NOT NULL,
    observed_value   NUMERIC(20, 6) NOT NULL,
    data_source      VARCHAR(64)    NOT NULL,
    data_freshness   VARCHAR(24)    NOT NULL,
    event_dedup_key  VARCHAR(160)   NOT NULL,
    message          TEXT           NOT NULL,
    triggered_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    UNIQUE (alert_id, event_dedup_key)
);
CREATE INDEX IF NOT EXISTS idx_alert_events_user ON alert_events(user_id, triggered_at DESC);
CREATE INDEX IF NOT EXISTS idx_alert_events_alert ON alert_events(alert_id, triggered_at DESC);

-- 3. IN-APP NOTIFICATIONS
CREATE TABLE IF NOT EXISTS notifications (
    id            UUID         PRIMARY KEY,
    user_id       UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category      VARCHAR(32)  NOT NULL DEFAULT 'PRICE_ALERT',
    title         VARCHAR(160) NOT NULL,
    message       TEXT         NOT NULL,
    symbol        VARCHAR(32),
    exchange_code VARCHAR(16),
    alert_id      UUID         REFERENCES price_alerts(id) ON DELETE SET NULL,
    dedup_key     VARCHAR(180) UNIQUE,
    is_read       BOOLEAN      NOT NULL DEFAULT FALSE,
    read_at       TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_notifications_user_read ON notifications(user_id, is_read, created_at DESC);

-- 4. EXTEND TRADING JOURNAL ADDITIVELY
ALTER TABLE trading_journal
    ADD COLUMN IF NOT EXISTS order_id          UUID         REFERENCES orders(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS entry_type        VARCHAR(32)  NOT NULL DEFAULT 'TRADE_REVIEW',
    ADD COLUMN IF NOT EXISTS setup_description TEXT,
    ADD COLUMN IF NOT EXISTS mistake_tags      VARCHAR(255),
    ADD COLUMN IF NOT EXISTS emotion_tags      VARCHAR(120),
    ADD COLUMN IF NOT EXISTS rating            INTEGER,
    ADD COLUMN IF NOT EXISTS review_status     VARCHAR(24)  NOT NULL DEFAULT 'OPEN';

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_journal_rating_range') THEN
        ALTER TABLE trading_journal
            ADD CONSTRAINT chk_journal_rating_range CHECK (rating IS NULL OR (rating >= 1 AND rating <= 5));
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_journal_user_strategy ON trading_journal(user_id, strategy);
CREATE INDEX IF NOT EXISTS idx_journal_trade ON trading_journal(trade_id);

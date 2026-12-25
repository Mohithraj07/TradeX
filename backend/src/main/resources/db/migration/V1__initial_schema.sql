-- =====================================================================
-- TradeX V1: Initial Relational Schema (PostgreSQL 16+)
-- Multi-User, Multi-Market Paper Trading & Financial Learning Platform
-- All monetary quantities use NUMERIC(20, 6) / NUMERIC(20, 4) — never float.
-- =====================================================================

-- 1. AUTHENTICATION & USERS
CREATE TABLE users (
    id              UUID PRIMARY KEY,
    email           VARCHAR(255) NOT NULL UNIQUE,
    username        VARCHAR(64)  NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    role            VARCHAR(32)  NOT NULL DEFAULT 'USER',
    status          VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE user_profiles (
    id              UUID PRIMARY KEY,
    user_id         UUID         NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    full_name       VARCHAR(150),
    phone           VARCHAR(32),
    country         VARCHAR(64)  DEFAULT 'IN',
    timezone        VARCHAR(64)  DEFAULT 'Asia/Kolkata',
    experience_lvl  VARCHAR(32)  DEFAULT 'BEGINNER',
    bio             TEXT,
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE user_settings (
    id                  UUID PRIMARY KEY,
    user_id             UUID         NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    theme               VARCHAR(16)  NOT NULL DEFAULT 'DARK',
    accent_color        VARCHAR(32)  NOT NULL DEFAULT 'EMERALD',
    default_market      VARCHAR(16)  NOT NULL DEFAULT 'NSE',
    show_edu_tips       BOOLEAN      NOT NULL DEFAULT TRUE,
    confirm_orders      BOOLEAN      NOT NULL DEFAULT TRUE,
    default_order_type  VARCHAR(16)  NOT NULL DEFAULT 'LIMIT',
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE user_sessions (
    id              UUID PRIMARY KEY,
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    device_info     VARCHAR(255),
    ip_address      VARCHAR(64),
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    last_active_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE refresh_tokens (
    id              UUID PRIMARY KEY,
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash      VARCHAR(255) NOT NULL UNIQUE,
    expires_at      TIMESTAMPTZ  NOT NULL,
    revoked         BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- 2. TRADING ACCOUNTS
CREATE TABLE trading_accounts (
    id                  UUID PRIMARY KEY,
    user_id             UUID           NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    account_number      VARCHAR(32)    NOT NULL UNIQUE,
    account_name        VARCHAR(120)   NOT NULL DEFAULT 'Primary Paper Account',
    account_type        VARCHAR(24)    NOT NULL DEFAULT 'PAPER',
    base_currency       VARCHAR(10)    NOT NULL DEFAULT 'INR',
    initial_capital     NUMERIC(20, 4) NOT NULL DEFAULT 5000000.0000,
    available_balance   NUMERIC(20, 4) NOT NULL DEFAULT 5000000.0000,
    reserved_balance    NUMERIC(20, 4) NOT NULL DEFAULT 0.0000,
    realized_pnl        NUMERIC(20, 4) NOT NULL DEFAULT 0.0000,
    leverage_enabled    BOOLEAN        NOT NULL DEFAULT FALSE,
    margin_enabled      BOOLEAN        NOT NULL DEFAULT FALSE,
    short_sell_enabled  BOOLEAN        NOT NULL DEFAULT FALSE,
    derivatives_enabled BOOLEAN        NOT NULL DEFAULT FALSE,
    status              VARCHAR(24)    NOT NULL DEFAULT 'ACTIVE',
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_available_non_negative CHECK (available_balance >= 0),
    CONSTRAINT chk_reserved_non_negative CHECK (reserved_balance >= 0)
);
CREATE INDEX idx_trading_accounts_user ON trading_accounts(user_id);

CREATE TABLE account_resets (
    id                  UUID PRIMARY KEY,
    account_id          UUID           NOT NULL REFERENCES trading_accounts(id),
    user_id             UUID           NOT NULL REFERENCES users(id),
    previous_capital    NUMERIC(20, 4) NOT NULL,
    previous_available  NUMERIC(20, 4) NOT NULL,
    new_capital         NUMERIC(20, 4) NOT NULL,
    reason              VARCHAR(255),
    reset_at            TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

-- 3. MARKETS & INSTRUMENTS
CREATE TABLE exchanges (
    id              UUID PRIMARY KEY,
    code            VARCHAR(16)  NOT NULL UNIQUE,
    name            VARCHAR(120) NOT NULL,
    country         VARCHAR(64)  NOT NULL,
    timezone        VARCHAR(64)  NOT NULL,
    currency        VARCHAR(10)  NOT NULL,
    open_time_local VARCHAR(10),
    close_time_local VARCHAR(10),
    is_24x7         BOOLEAN      NOT NULL DEFAULT FALSE,
    active          BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE asset_classes (
    id              UUID PRIMARY KEY,
    code            VARCHAR(32)  NOT NULL UNIQUE,
    name            VARCHAR(80)  NOT NULL,
    description     TEXT
);

CREATE TABLE instruments (
    id                  UUID PRIMARY KEY,
    symbol              VARCHAR(32)    NOT NULL,
    display_name        VARCHAR(160)   NOT NULL,
    exchange_code       VARCHAR(16)    NOT NULL REFERENCES exchanges(code),
    asset_class_code    VARCHAR(32)    NOT NULL REFERENCES asset_classes(code),
    currency            VARCHAR(10)    NOT NULL,
    sector              VARCHAR(80),
    industry            VARCHAR(120),
    isin                VARCHAR(32),
    lot_size            INTEGER        NOT NULL DEFAULT 1,
    tick_size           NUMERIC(12, 6) NOT NULL DEFAULT 0.050000,
    min_quantity        NUMERIC(20, 8) NOT NULL DEFAULT 1.00000000,
    decimal_precision   INTEGER        NOT NULL DEFAULT 2,
    is_index            BOOLEAN        NOT NULL DEFAULT FALSE,
    tradable            BOOLEAN        NOT NULL DEFAULT TRUE,
    trading_status      VARCHAR(24)    NOT NULL DEFAULT 'ACTIVE',
    reference_price     NUMERIC(20, 6) NOT NULL DEFAULT 0.000000,
    previous_close      NUMERIC(20, 6) NOT NULL DEFAULT 0.000000,
    market_cap_usd      NUMERIC(24, 2),
    data_provider       VARCHAR(64)    NOT NULL DEFAULT 'SIMULATED',
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    UNIQUE (symbol, exchange_code)
);
CREATE INDEX idx_instruments_exchange ON instruments(exchange_code);
CREATE INDEX idx_instruments_symbol ON instruments(symbol);

CREATE TABLE market_holidays (
    id              UUID PRIMARY KEY,
    exchange_code   VARCHAR(16)  NOT NULL REFERENCES exchanges(code),
    holiday_date    DATE         NOT NULL,
    name            VARCHAR(120) NOT NULL,
    UNIQUE (exchange_code, holiday_date)
);

-- 4. MARKET DATA & FX
CREATE TABLE market_quotes (
    id              UUID PRIMARY KEY,
    instrument_id   UUID           NOT NULL UNIQUE REFERENCES instruments(id) ON DELETE CASCADE,
    symbol          VARCHAR(32)    NOT NULL,
    exchange_code   VARCHAR(16)    NOT NULL,
    last_price      NUMERIC(20, 6) NOT NULL,
    previous_close  NUMERIC(20, 6) NOT NULL,
    day_open        NUMERIC(20, 6),
    day_high        NUMERIC(20, 6),
    day_low         NUMERIC(20, 6),
    change_amount   NUMERIC(20, 6) NOT NULL DEFAULT 0,
    change_percent  NUMERIC(12, 4) NOT NULL DEFAULT 0,
    volume          NUMERIC(24, 4) NOT NULL DEFAULT 0,
    bid_price       NUMERIC(20, 6),
    ask_price       NUMERIC(20, 6),
    bid_qty         NUMERIC(20, 4),
    ask_qty         NUMERIC(20, 4),
    freshness       VARCHAR(24)    NOT NULL DEFAULT 'SIMULATED',
    source          VARCHAR(64)    NOT NULL DEFAULT 'SIMULATED',
    quote_timestamp TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE TABLE ohlcv_candles (
    id              UUID PRIMARY KEY,
    instrument_id   UUID           NOT NULL REFERENCES instruments(id) ON DELETE CASCADE,
    timeframe       VARCHAR(10)    NOT NULL,
    open_time       TIMESTAMPTZ    NOT NULL,
    open_price      NUMERIC(20, 6) NOT NULL,
    high_price      NUMERIC(20, 6) NOT NULL,
    low_price       NUMERIC(20, 6) NOT NULL,
    close_price     NUMERIC(20, 6) NOT NULL,
    volume          NUMERIC(24, 4) NOT NULL DEFAULT 0,
    source          VARCHAR(64)    NOT NULL DEFAULT 'SIMULATED',
    UNIQUE (instrument_id, timeframe, open_time)
);
CREATE INDEX idx_candles_lookup ON ohlcv_candles(instrument_id, timeframe, open_time DESC);

CREATE TABLE fx_rates (
    id              UUID PRIMARY KEY,
    base_currency   VARCHAR(10)    NOT NULL,
    quote_currency  VARCHAR(10)    NOT NULL,
    rate            NUMERIC(20, 8) NOT NULL,
    source          VARCHAR(64)    NOT NULL,
    freshness       VARCHAR(24)    NOT NULL DEFAULT 'SIMULATED',
    fetched_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    UNIQUE (base_currency, quote_currency)
);

-- 5. CHARGE CONFIGURATIONS (Configurable — never hardcoded)
CREATE TABLE charge_configurations (
    id                  UUID PRIMARY KEY,
    exchange_code       VARCHAR(16)    NOT NULL,
    trade_segment       VARCHAR(24)    NOT NULL DEFAULT 'DELIVERY',
    brokerage_pct       NUMERIC(10, 6) NOT NULL DEFAULT 0.000000,
    brokerage_flat_max  NUMERIC(12, 4) NOT NULL DEFAULT 20.0000,
    stt_buy_pct         NUMERIC(10, 6) NOT NULL DEFAULT 0.000000,
    stt_sell_pct        NUMERIC(10, 6) NOT NULL DEFAULT 0.000000,
    exchange_txn_pct    NUMERIC(10, 6) NOT NULL DEFAULT 0.000000,
    gst_pct             NUMERIC(10, 6) NOT NULL DEFAULT 0.180000,
    sebi_fee_pct        NUMERIC(10, 6) NOT NULL DEFAULT 0.000001,
    stamp_duty_buy_pct  NUMERIC(10, 6) NOT NULL DEFAULT 0.000150,
    currency            VARCHAR(10)    NOT NULL DEFAULT 'INR',
    effective_from      DATE           NOT NULL DEFAULT CURRENT_DATE,
    notes               TEXT,
    UNIQUE (exchange_code, trade_segment)
);

-- 6. ORDERS, EVENTS, TRADES & FILLS
CREATE TABLE orders (
    id                  UUID PRIMARY KEY,
    order_number        VARCHAR(40)    NOT NULL UNIQUE,
    user_id             UUID           NOT NULL REFERENCES users(id),
    account_id          UUID           NOT NULL REFERENCES trading_accounts(id),
    instrument_id       UUID           NOT NULL REFERENCES instruments(id),
    symbol              VARCHAR(32)    NOT NULL,
    exchange_code       VARCHAR(16)    NOT NULL,
    currency            VARCHAR(10)    NOT NULL,
    side                VARCHAR(8)     NOT NULL,
    order_type          VARCHAR(20)    NOT NULL,
    validity            VARCHAR(12)    NOT NULL DEFAULT 'DAY',
    quantity            NUMERIC(20, 8) NOT NULL,
    filled_quantity     NUMERIC(20, 8) NOT NULL DEFAULT 0,
    remaining_quantity  NUMERIC(20, 8) NOT NULL,
    limit_price         NUMERIC(20, 6),
    trigger_price       NUMERIC(20, 6),
    average_fill_price  NUMERIC(20, 6),
    fx_rate_to_inr      NUMERIC(20, 8) NOT NULL DEFAULT 1.00000000,
    reserved_amount_inr NUMERIC(20, 4) NOT NULL DEFAULT 0,
    estimated_charges   NUMERIC(20, 4) NOT NULL DEFAULT 0,
    actual_charges      NUMERIC(20, 4) NOT NULL DEFAULT 0,
    status              VARCHAR(24)    NOT NULL,
    rejection_reason    TEXT,
    idempotency_key     VARCHAR(100),
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_order_qty_positive CHECK (quantity > 0),
    UNIQUE (user_id, idempotency_key)
);
CREATE INDEX idx_orders_user_status ON orders(user_id, status, created_at DESC);
CREATE INDEX idx_orders_account ON orders(account_id, created_at DESC);

CREATE TABLE order_events (
    id              UUID PRIMARY KEY,
    order_id        UUID         NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    event_type      VARCHAR(32)  NOT NULL,
    previous_status VARCHAR(24),
    new_status      VARCHAR(24)  NOT NULL,
    message         TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_order_events_order ON order_events(order_id, created_at);

CREATE TABLE trades (
    id                  UUID PRIMARY KEY,
    trade_number        VARCHAR(40)    NOT NULL UNIQUE,
    order_id            UUID           NOT NULL REFERENCES orders(id),
    user_id             UUID           NOT NULL REFERENCES users(id),
    account_id          UUID           NOT NULL REFERENCES trading_accounts(id),
    instrument_id       UUID           NOT NULL REFERENCES instruments(id),
    symbol              VARCHAR(32)    NOT NULL,
    exchange_code       VARCHAR(16)    NOT NULL,
    side                VARCHAR(8)     NOT NULL,
    quantity            NUMERIC(20, 8) NOT NULL,
    price               NUMERIC(20, 6) NOT NULL,
    currency            VARCHAR(10)    NOT NULL,
    fx_rate_to_inr      NUMERIC(20, 8) NOT NULL DEFAULT 1.00000000,
    gross_value         NUMERIC(20, 4) NOT NULL,
    gross_value_inr     NUMERIC(20, 4) NOT NULL,
    brokerage           NUMERIC(20, 4) NOT NULL DEFAULT 0,
    taxes_and_fees      NUMERIC(20, 4) NOT NULL DEFAULT 0,
    total_charges_inr   NUMERIC(20, 4) NOT NULL DEFAULT 0,
    realized_pnl_inr    NUMERIC(20, 4) NOT NULL DEFAULT 0,
    slippage_amount     NUMERIC(20, 6) NOT NULL DEFAULT 0,
    execution_mode      VARCHAR(24)    NOT NULL DEFAULT 'SIMULATED',
    executed_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_trades_user ON trades(user_id, executed_at DESC);

-- 7. DOUBLE-ENTRY IMMUTABLE LEDGER
CREATE TABLE ledger_entries (
    id              UUID PRIMARY KEY,
    account_id      UUID           NOT NULL REFERENCES trading_accounts(id),
    user_id         UUID           NOT NULL REFERENCES users(id),
    reference_type  VARCHAR(32)    NOT NULL,
    reference_id    UUID,
    entry_group_id  UUID           NOT NULL,
    ledger_account  VARCHAR(40)    NOT NULL,
    direction       VARCHAR(8)     NOT NULL, -- DEBIT or CREDIT
    amount          NUMERIC(20, 4) NOT NULL,
    currency        VARCHAR(10)    NOT NULL DEFAULT 'INR',
    description     TEXT           NOT NULL,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_ledger_amount_positive CHECK (amount >= 0)
);
CREATE INDEX idx_ledger_account_time ON ledger_entries(account_id, created_at DESC);
CREATE INDEX idx_ledger_group ON ledger_entries(entry_group_id);

-- 8. PORTFOLIO & HOLDINGS
CREATE TABLE holdings (
    id                  UUID PRIMARY KEY,
    user_id             UUID           NOT NULL REFERENCES users(id),
    account_id          UUID           NOT NULL REFERENCES trading_accounts(id),
    instrument_id       UUID           NOT NULL REFERENCES instruments(id),
    symbol              VARCHAR(32)    NOT NULL,
    exchange_code       VARCHAR(16)    NOT NULL,
    currency            VARCHAR(10)    NOT NULL,
    quantity            NUMERIC(20, 8) NOT NULL DEFAULT 0,
    reserved_quantity   NUMERIC(20, 8) NOT NULL DEFAULT 0,
    avg_buy_price       NUMERIC(20, 6) NOT NULL DEFAULT 0,
    avg_buy_fx_rate     NUMERIC(20, 8) NOT NULL DEFAULT 1.00000000,
    invested_amount     NUMERIC(20, 4) NOT NULL DEFAULT 0,
    invested_amount_inr NUMERIC(20, 4) NOT NULL DEFAULT 0,
    realized_pnl_inr    NUMERIC(20, 4) NOT NULL DEFAULT 0,
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_holding_qty_non_negative CHECK (quantity >= 0),
    CONSTRAINT chk_holding_reserved_non_negative CHECK (reserved_quantity >= 0),
    UNIQUE (account_id, instrument_id)
);
CREATE INDEX idx_holdings_user ON holdings(user_id);

-- 9. WATCHLISTS
CREATE TABLE watchlists (
    id              UUID PRIMARY KEY,
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name            VARCHAR(80)  NOT NULL,
    description     VARCHAR(255),
    is_default      BOOLEAN      NOT NULL DEFAULT FALSE,
    sort_order      INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, name)
);

CREATE TABLE watchlist_items (
    id              UUID PRIMARY KEY,
    watchlist_id    UUID         NOT NULL REFERENCES watchlists(id) ON DELETE CASCADE,
    instrument_id   UUID         NOT NULL REFERENCES instruments(id) ON DELETE CASCADE,
    sort_order      INTEGER      NOT NULL DEFAULT 0,
    notes           VARCHAR(500),
    added_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (watchlist_id, instrument_id)
);

-- 10. RISK MANAGEMENT
CREATE TABLE risk_limits (
    id                          UUID PRIMARY KEY,
    user_id                     UUID           NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    account_id                  UUID           NOT NULL UNIQUE REFERENCES trading_accounts(id) ON DELETE CASCADE,
    max_order_value_inr         NUMERIC(20, 4) NOT NULL DEFAULT 1000000.0000,
    max_position_value_inr      NUMERIC(20, 4) NOT NULL DEFAULT 2000000.0000,
    max_daily_loss_inr          NUMERIC(20, 4) NOT NULL DEFAULT 250000.0000,
    max_portfolio_exposure_pct  NUMERIC(6, 2)  NOT NULL DEFAULT 95.00,
    enforce_limits              BOOLEAN        NOT NULL DEFAULT TRUE,
    updated_at                  TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

-- 11. TRADING JOURNAL
CREATE TABLE trading_journal (
    id              UUID PRIMARY KEY,
    user_id         UUID           NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    trade_id        UUID           REFERENCES trades(id) ON DELETE SET NULL,
    symbol          VARCHAR(32),
    exchange_code   VARCHAR(16),
    strategy        VARCHAR(80),
    entry_reason    TEXT,
    exit_reason     TEXT,
    target_price    NUMERIC(20, 6),
    stop_loss       NUMERIC(20, 6),
    actual_pnl_inr  NUMERIC(20, 4),
    mistakes        TEXT,
    lessons_learned TEXT,
    notes           TEXT,
    sentiment       VARCHAR(24),
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_journal_user ON trading_journal(user_id, created_at DESC);

-- 12. LEARNING CENTRE
CREATE TABLE learning_modules (
    id              UUID PRIMARY KEY,
    slug            VARCHAR(80)  NOT NULL UNIQUE,
    title           VARCHAR(160) NOT NULL,
    category        VARCHAR(64)  NOT NULL,
    difficulty      VARCHAR(24)  NOT NULL DEFAULT 'BEGINNER',
    duration_min    INTEGER      NOT NULL DEFAULT 10,
    summary         TEXT         NOT NULL,
    content_md      TEXT         NOT NULL,
    related_feature VARCHAR(64),
    sort_order      INTEGER      NOT NULL DEFAULT 0
);

CREATE TABLE learning_progress (
    id              UUID PRIMARY KEY,
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    module_id       UUID         NOT NULL REFERENCES learning_modules(id) ON DELETE CASCADE,
    status          VARCHAR(24)  NOT NULL DEFAULT 'NOT_STARTED',
    progress_pct    INTEGER      NOT NULL DEFAULT 0,
    completed_at    TIMESTAMPTZ,
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, module_id)
);

-- 13. HISTORICAL SIMULATION & BACKTESTING
CREATE TABLE simulation_sessions (
    id                  UUID PRIMARY KEY,
    user_id             UUID           NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name                VARCHAR(140)   NOT NULL,
    instrument_id       UUID           NOT NULL REFERENCES instruments(id),
    symbol              VARCHAR(32)    NOT NULL,
    timeframe           VARCHAR(10)    NOT NULL DEFAULT '1D',
    starting_capital    NUMERIC(20, 4) NOT NULL DEFAULT 1000000.0000,
    cash_balance        NUMERIC(20, 4) NOT NULL DEFAULT 1000000.0000,
    position_qty        NUMERIC(20, 8) NOT NULL DEFAULT 0,
    avg_entry_price     NUMERIC(20, 6) NOT NULL DEFAULT 0,
    current_bar_index   INTEGER        NOT NULL DEFAULT 0,
    realized_pnl        NUMERIC(20, 4) NOT NULL DEFAULT 0,
    status              VARCHAR(24)    NOT NULL DEFAULT 'ACTIVE',
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE TABLE simulation_orders (
    id              UUID PRIMARY KEY,
    session_id      UUID           NOT NULL REFERENCES simulation_sessions(id) ON DELETE CASCADE,
    bar_index       INTEGER        NOT NULL,
    side            VARCHAR(8)     NOT NULL,
    quantity        NUMERIC(20, 8) NOT NULL,
    price           NUMERIC(20, 6) NOT NULL,
    pnl             NUMERIC(20, 4) NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

-- 14. RESEARCH: FUNDAMENTALS, NEWS & ECONOMIC CALENDAR
CREATE TABLE company_fundamentals (
    id              UUID PRIMARY KEY,
    instrument_id   UUID           NOT NULL UNIQUE REFERENCES instruments(id) ON DELETE CASCADE,
    overview        TEXT,
    market_cap      NUMERIC(24, 2),
    pe_ratio        NUMERIC(12, 4),
    pb_ratio        NUMERIC(12, 4),
    eps             NUMERIC(14, 4),
    revenue         NUMERIC(24, 2),
    net_profit      NUMERIC(24, 2),
    debt_to_equity  NUMERIC(12, 4),
    roe_pct         NUMERIC(10, 4),
    roce_pct        NUMERIC(10, 4),
    dividend_yield  NUMERIC(10, 4),
    currency        VARCHAR(10)    NOT NULL,
    source          VARCHAR(64)    NOT NULL,
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE TABLE market_news (
    id              UUID PRIMARY KEY,
    headline        VARCHAR(320) NOT NULL,
    summary         TEXT,
    publisher       VARCHAR(120) NOT NULL,
    article_url     VARCHAR(500),
    category        VARCHAR(40)  NOT NULL,
    symbols         VARCHAR(255),
    published_at    TIMESTAMPTZ  NOT NULL,
    source          VARCHAR(64)  NOT NULL
);

CREATE TABLE economic_events (
    id              UUID PRIMARY KEY,
    event_name      VARCHAR(200) NOT NULL,
    country         VARCHAR(64)  NOT NULL,
    category        VARCHAR(40)  NOT NULL,
    importance      VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM',
    event_time      TIMESTAMPTZ  NOT NULL,
    actual_value    VARCHAR(64),
    forecast_value  VARCHAR(64),
    previous_value  VARCHAR(64),
    source          VARCHAR(80)  NOT NULL,
    verified        BOOLEAN      NOT NULL DEFAULT FALSE
);

-- 15. DAILY PORTFOLIO SNAPSHOTS
CREATE TABLE daily_snapshots (
    id              UUID PRIMARY KEY,
    user_id         UUID           NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    account_id      UUID           NOT NULL REFERENCES trading_accounts(id) ON DELETE CASCADE,
    snapshot_date   DATE           NOT NULL,
    total_equity    NUMERIC(20, 4) NOT NULL,
    cash_balance    NUMERIC(20, 4) NOT NULL,
    invested_value  NUMERIC(20, 4) NOT NULL,
    unrealized_pnl  NUMERIC(20, 4) NOT NULL,
    realized_pnl    NUMERIC(20, 4) NOT NULL,
    UNIQUE (account_id, snapshot_date)
);

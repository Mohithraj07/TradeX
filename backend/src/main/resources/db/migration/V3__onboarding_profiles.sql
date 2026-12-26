-- =====================================================================
-- TradeX V3: Guided Onboarding, Trading, Optional Financial & Learning
--            Profiles (Strictly Additive & Backward-Compatible)
-- =====================================================================
-- ZERO changes to existing users, password hashes, roles, accounts,
-- balances, orders, holdings, watchlists, journals, or ledger entries.
-- NEVER stores bank details, PAN, Aadhaar, card numbers, or exact salary.

ALTER TABLE user_profiles
    ADD COLUMN IF NOT EXISTS state_region       VARCHAR(100),
    ADD COLUMN IF NOT EXISTS preferred_language VARCHAR(32) DEFAULT 'en',
    ADD COLUMN IF NOT EXISTS avatar_url         VARCHAR(500);

CREATE TABLE IF NOT EXISTS trading_profiles (
    id                  UUID PRIMARY KEY,
    user_id             UUID         NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    experience_level    VARCHAR(32)  NOT NULL DEFAULT 'BEGINNER',
    prior_experience    VARCHAR(32)  DEFAULT 'NEVER',
    preferred_markets   VARCHAR(255),
    preferred_styles    VARCHAR(255),
    primary_goals       VARCHAR(500),
    default_exchange    VARCHAR(16)  DEFAULT 'NSE',
    preferred_benchmark VARCHAR(32)  DEFAULT 'NIFTY50',
    preferred_order_type VARCHAR(20) DEFAULT 'LIMIT',
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Optional, range-only financial profile (no exact salary or bank credentials)
CREATE TABLE IF NOT EXISTS financial_profiles (
    id                    UUID PRIMARY KEY,
    user_id               UUID         NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    monthly_income_range  VARCHAR(40),
    monthly_savings_range VARCHAR(40),
    investing_experience  VARCHAR(32),
    risk_tolerance        VARCHAR(24),
    investment_horizon    VARCHAR(24),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS learning_preferences (
    id                UUID PRIMARY KEY,
    user_id           UUID         NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    preferred_methods VARCHAR(255),
    learning_goals    VARCHAR(500),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS onboarding_status (
    id                        UUID PRIMARY KEY,
    user_id                   UUID         NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    completed                 BOOLEAN      NOT NULL DEFAULT FALSE,
    financial_profile_skipped BOOLEAN      NOT NULL DEFAULT FALSE,
    terms_accepted_at         TIMESTAMPTZ,
    privacy_accepted_at       TIMESTAMPTZ,
    paper_ack_at              TIMESTAMPTZ,
    completed_at              TIMESTAMPTZ,
    updated_at                TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

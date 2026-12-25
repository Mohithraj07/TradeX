-- =====================================================================
-- TradeX V2: Seed Reference Data (Exchanges, Asset Classes, Charges,
--            Representative Multi-Market Instruments, FX, Learning)
-- NOTE: All equity/index reference prices are clearly tagged SIMULATED
--       and are never presented as live exchange feeds.
-- =====================================================================

-- Exchanges
INSERT INTO exchanges (id, code, name, country, timezone, currency, open_time_local, close_time_local, is_24x7, active) VALUES
('11111111-1111-1111-1111-111111111101', 'NSE', 'National Stock Exchange of India', 'IN', 'Asia/Kolkata', 'INR', '09:15', '15:30', FALSE, TRUE),
('11111111-1111-1111-1111-111111111102', 'BSE', 'Bombay Stock Exchange', 'IN', 'Asia/Kolkata', 'INR', '09:15', '15:30', FALSE, TRUE),
('11111111-1111-1111-1111-111111111103', 'NASDAQ', 'NASDAQ Stock Market', 'US', 'America/New_York', 'USD', '09:30', '16:00', FALSE, TRUE),
('11111111-1111-1111-1111-111111111104', 'NYSE', 'New York Stock Exchange', 'US', 'America/New_York', 'USD', '09:30', '16:00', FALSE, TRUE),
('11111111-1111-1111-1111-111111111105', 'CRYPTO', 'Cryptocurrency Spot Markets', 'GLOBAL', 'UTC', 'USD', '00:00', '23:59', TRUE, TRUE);

-- Asset Classes
INSERT INTO asset_classes (id, code, name, description) VALUES
('22222222-2222-2222-2222-222222222201', 'EQUITY', 'Equities', 'Common shares listed on regulated stock exchanges'),
('22222222-2222-2222-2222-222222222202', 'INDEX', 'Market Indices', 'Benchmark market indices tracking baskets of equities'),
('22222222-2222-2222-2222-222222222203', 'CRYPTO', 'Cryptocurrency', 'Digital assets traded 24/7 on public spot markets');

-- Charge Configurations (Simulated educational estimates)
INSERT INTO charge_configurations (id, exchange_code, trade_segment, brokerage_pct, brokerage_flat_max, stt_buy_pct, stt_sell_pct, exchange_txn_pct, gst_pct, sebi_fee_pct, stamp_duty_buy_pct, currency, notes) VALUES
('33333333-3333-3333-3333-333333333301', 'NSE', 'DELIVERY', 0.000000, 0.00, 0.001000, 0.001000, 0.000030, 0.180000, 0.000001, 0.000150, 'INR', 'Educational NSE equity delivery simulation'),
('33333333-3333-3333-3333-333333333302', 'BSE', 'DELIVERY', 0.000000, 0.00, 0.001000, 0.001000, 0.000038, 0.180000, 0.000001, 0.000150, 'INR', 'Educational BSE equity delivery simulation'),
('33333333-3333-3333-3333-333333333303', 'NASDAQ', 'DELIVERY', 0.000000, 0.00, 0.000000, 0.000000, 0.000028, 0.000000, 0.000000, 0.000000, 'USD', 'Educational US equity zero-commission simulation'),
('33333333-3333-3333-3333-333333333304', 'NYSE', 'DELIVERY', 0.000000, 0.00, 0.000000, 0.000000, 0.000028, 0.000000, 0.000000, 0.000000, 'USD', 'Educational US equity zero-commission simulation'),
('33333333-3333-3333-3333-333333333305', 'CRYPTO', 'DELIVERY', 0.001000, 99999.00, 0.000000, 0.000000, 0.000000, 0.000000, 0.000000, 0.000000, 'USD', 'Educational 0.10% crypto spot taker fee simulation');

-- Default FX reference rates (clearly labeled SIMULATED until Frankfurter API updates them)
INSERT INTO fx_rates (id, base_currency, quote_currency, rate, source, freshness, fetched_at) VALUES
('44444444-4444-4444-4444-444444444401', 'USD', 'INR', 84.50000000, 'SIMULATED_BASELINE', 'SIMULATED', NOW()),
('44444444-4444-4444-4444-444444444402', 'INR', 'USD', 0.01183432, 'SIMULATED_BASELINE', 'SIMULATED', NOW()),
('44444444-4444-4444-4444-444444444403', 'USDT', 'USD', 1.00000000, 'SIMULATED_BASELINE', 'SIMULATED', NOW()),
('44444444-4444-4444-4444-444444444404', 'INR', 'INR', 1.00000000, 'IDENTITY', 'LIVE', NOW());

-- Core Learning Modules (Original educational content)
INSERT INTO learning_modules (id, slug, title, category, difficulty, duration_min, summary, content_md, related_feature, sort_order) VALUES
('55555555-5555-5555-5555-555555555501', 'stock-market-basics', 'Stock Market Fundamentals', 'FOUNDATIONS', 'BEGINNER', 12,
 'Understand how NSE, BSE, NASDAQ, and NYSE operate, what shares represent, and how prices move.',
 '## Stock Market Fundamentals\n\nA stock represents fractional ownership in a public company. Exchanges like **NSE** and **BSE** (India) and **NASDAQ** and **NYSE** (United States) match buyers and sellers transparently.\n\n### Key Concepts\n- **Market Cap**: Share Price x Total Shares Outstanding.\n- **Volume**: Number of shares traded in a session.\n- **Liquidity**: How easily an asset can be bought or sold without moving its price.\n\n> In TradeX, all orders execute in **PAPER MODE** using virtual capital so you can practice risk-free.',
 'MARKETS', 1),
('55555555-5555-5555-5555-555555555502', 'order-types-explained', 'Mastering Order Types', 'EXECUTION', 'BEGINNER', 15,
 'Learn when to use Market, Limit, Stop-Loss, and Stop-Limit orders with practical TradeX examples.',
 '## Order Types\n\n1. **Market Order**: Executes immediately at the best available bid/ask price (includes spread and slippage).\n2. **Limit Order**: Executes only at your specified price or better. Great for controlling entry price.\n3. **Stop-Loss Order**: Triggers a market exit if price reaches your trigger level to limit downside.\n4. **Stop-Limit Order**: Triggers a limit order at your chosen price once the trigger is hit.\n\nTry switching between Market and Limit orders in the **Trading Terminal** to see how reservations differ.',
 'TRADING', 2),
('55555555-5555-5555-5555-555555555503', 'risk-management-101', 'Risk Management & Position Sizing', 'RISK', 'INTERMEDIATE', 18,
 'Protect your capital using the 1%–2% rule, stop-losses, and risk/reward ratios.',
 '## Risk Management & Position Sizing\n\nProfessional traders focus on **capital preservation** before profits.\n\n### Formula\n- **Risk per Share** = `|Entry Price - Stop Loss|`\n- **Position Size** = `Max Capital at Risk / Risk per Share`\n- **Risk/Reward Ratio** = `(Target - Entry) / (Entry - Stop Loss)`\n\nUse the built-in **Risk Calculator** directly inside the Order Panel before submitting any trade.',
 'RISK_CALCULATOR', 3),
('55555555-5555-5555-5555-555555555504', 'candlesticks-and-indicators', 'Reading Candlestick Charts & Indicators', 'TECHNICAL', 'INTERMEDIATE', 20,
 'Interpret OHLC candlesticks, SMA, EMA, RSI, MACD, and Bollinger Bands.',
 '## Candlesticks & Technical Indicators\n\nEach candle summarizes four prices over a timeframe: **Open, High, Low, Close**.\n\n- **SMA / EMA**: Trend-following moving averages.\n- **RSI (14)**: Momentum oscillator (above 70 overbought, below 30 oversold).\n- **MACD**: Measures momentum shifts between fast and slow EMAs.\n- **Bollinger Bands**: Volatility envelope around a 20-period moving average.\n\nOpen the **Trading Terminal** to toggle indicators live on any chart.',
 'CHARTS', 4),
('55555555-5555-5555-5555-555555555505', 'multi-currency-fx-impact', 'Global Investing & Currency Impact', 'GLOBAL', 'INTERMEDIATE', 12,
 'Understand how USD/INR exchange rates affect returns on US stocks and crypto.',
 '## Currency Impact on Global Returns\n\nWhen an INR-based investor buys a US stock like AAPL:\n- **Equity Return**: Change in the USD share price.\n- **FX Return**: Change in the USD/INR rate between buy and sell.\n\nTradeX preserves the **original transaction currency and FX rate** on every trade and ledger entry so you can separate stock performance from currency movement.',
 'PORTFOLIO', 5),
('55555555-5555-5555-5555-555555555506', 'crypto-spot-markets', 'Cryptocurrency Markets & 24/7 Volatility', 'CRYPTO', 'BEGINNER', 14,
 'Learn how 24/7 crypto markets differ from traditional stock exchanges.',
 '## Cryptocurrency Spot Markets\n\nUnlike NSE or NASDAQ, crypto markets operate **24/7/365** with fractional decimal quantities (e.g., 0.005 BTC).\n\nTradeX attempts to fetch free public spot prices from **Coinbase public API** and falls back transparently to clearly labeled `SIMULATED` mode if offline or rate-limited.',
 'MARKETS', 6);

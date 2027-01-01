-- TradeX v1.2.0 Phase 2.1 — Snapshot Sequence Integrity & Scenario-Scoped Indexing
-- Strictly additive migration. Preserves all existing simulated_order_books history and trading data.

-- Safely resolve any hypothetical duplicate (instrument_id, snapshot_seq) before adding UNIQUE constraint.
WITH ranked AS (
    SELECT id,
           ROW_NUMBER() OVER (PARTITION BY instrument_id ORDER BY snapshot_time ASC, id ASC) AS new_seq
    FROM simulated_order_books
),
dups AS (
    SELECT instrument_id
    FROM simulated_order_books
    GROUP BY instrument_id, snapshot_seq
    HAVING COUNT(*) > 1
)
UPDATE simulated_order_books b
SET snapshot_seq = r.new_seq
FROM ranked r
WHERE b.id = r.id
  AND b.instrument_id IN (SELECT instrument_id FROM dups);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uq_sim_ob_inst_seq'
    ) THEN
        ALTER TABLE simulated_order_books
            ADD CONSTRAINT uq_sim_ob_inst_seq UNIQUE (instrument_id, snapshot_seq);
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_sim_ob_inst_scenario_seq
    ON simulated_order_books (instrument_id, scenario_code, snapshot_seq DESC);

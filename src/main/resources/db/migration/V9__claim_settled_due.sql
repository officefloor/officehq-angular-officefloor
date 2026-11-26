-- The due a claim had when it was settled, kept so later rate or grade changes do not alter it.
-- NULL for a claim not settled, or settled while its grade had no rate (its due then stays live).
ALTER TABLE claim ADD COLUMN settled_due DECIMAL(14,2);

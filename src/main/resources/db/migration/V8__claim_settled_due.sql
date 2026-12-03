-- A settled claim's due, fixed when it was settled: its amount times its person's grade rate at that
-- moment, rounded half up to cents. Later rate or grade changes do not alter it. Null for a claim that
-- is not settled, or one settled while its grade had no rate (its due stays live).
ALTER TABLE claim ADD COLUMN settled_due DECIMAL(14,2);

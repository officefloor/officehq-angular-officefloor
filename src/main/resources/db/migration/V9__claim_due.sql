-- A settled claim's due, fixed when it was settled: its amount times its person's grade rate / 100
-- at that moment, in cents rounded half up. NULL while not settled, or when the grade had no rate
-- then (such a claim's due stays live).
ALTER TABLE claim ADD COLUMN due_cents BIGINT;

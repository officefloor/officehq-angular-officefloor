-- A settled claim's due, fixed when it is settled: its amount times its person's grade's rate at
-- that moment, divided by 100 and rounded half up to two decimals. Later rate or grade changes do
-- not alter it. NULL for a claim that is not settled, or that was settled while its grade had no
-- rate (such a claim's due stays live).
ALTER TABLE claim ADD COLUMN settled_due DECIMAL(15, 2);

-- A settled claim's due, fixed when it was settled: the amount times its person's grade's rate at that
-- moment. Later rate (or grade) changes do not alter it. NULL for a claim that is not settled, or that was
-- settled while its grade had no rate (its due stays live). Claims settled before this column existed keep
-- a live due.
ALTER TABLE claim ADD COLUMN settled_due DECIMAL(16, 2);

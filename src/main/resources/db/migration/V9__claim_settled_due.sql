-- A settled claim's due, fixed when it was settled: the amount times its person's grade rate at that
-- moment, divided by 100 and rounded half up to whole cents. Later rate or grade changes do not alter
-- it. Null for a claim that is not settled, or that was settled while its grade had no rate (n/a):
-- such a claim's due stays live.
ALTER TABLE claim ADD COLUMN settled_due DECIMAL(14, 2);

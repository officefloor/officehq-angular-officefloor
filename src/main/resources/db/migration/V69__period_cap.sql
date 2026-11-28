-- A period's cap on open claims per person: at most this many OPEN or PENDING claims of one person
-- may belong to the period (by due-by); NULL for no cap. Opening one more is refused.
ALTER TABLE period ADD COLUMN cap INTEGER;
ALTER TABLE period ADD CONSTRAINT period_cap_positive CHECK (cap IS NULL OR cap > 0);

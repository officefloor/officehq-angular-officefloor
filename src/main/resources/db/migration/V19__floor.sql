-- The sheet's floor, in cents: a claim's live due is at least it (when a rate applies). Starts at 1.00.
ALTER TABLE sheet ADD COLUMN floor_cents BIGINT DEFAULT 100 NOT NULL CHECK (floor_cents >= 0);

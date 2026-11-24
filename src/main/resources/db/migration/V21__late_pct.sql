-- A sheet's late percent in hundredths of a percent: an overdue claim's due gains this share of its
-- figure for every full 30 days it is overdue. Starts at 0.00.
ALTER TABLE sheet ADD COLUMN late_bp BIGINT DEFAULT 0 NOT NULL CHECK (late_bp >= 0);

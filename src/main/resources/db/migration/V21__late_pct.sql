-- The sheet's late percent, in hundredths of a percent: an overdue claim gains it of its figure for every full
-- 30 days it is overdue. Starts at 0.00.
ALTER TABLE sheet ADD COLUMN late_pct_bp BIGINT DEFAULT 0 NOT NULL CHECK (late_pct_bp >= 0);

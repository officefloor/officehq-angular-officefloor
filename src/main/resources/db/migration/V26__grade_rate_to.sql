-- A rate may carry a to-date: it applies through that date. A date after it, with no later rate in
-- force, has no rate (its claims' due is n/a). A null to-date: open-ended.
ALTER TABLE grade_rate ADD COLUMN to_date DATE;

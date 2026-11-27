-- A rate can carry a to-date: it applies through that date, inclusive. NULL = no end.
ALTER TABLE grade_rate ADD COLUMN to_date DATE;

-- A rate can carry a to-date (inclusive; null: open-ended). A claim dated after the to-date of the
-- rate that would apply to it has no rate.
ALTER TABLE rate ADD COLUMN to_date DATE;

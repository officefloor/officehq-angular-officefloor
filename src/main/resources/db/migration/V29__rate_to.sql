-- A rate can carry a to-date: it applies through that date (inclusive). A claim dated after the
-- to-date of the rate that would apply to it (the one whose from-date is the latest on or before the
-- claim's date) has no rate. A rate with no to-date (null) applies with no end.
ALTER TABLE rate ADD COLUMN to_date DATE;

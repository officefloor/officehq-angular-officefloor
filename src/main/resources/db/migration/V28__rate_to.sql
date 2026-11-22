-- A rate can carry a to-date: it applies through it (NULL: open-ended). A claim dated after the
-- to-date of the rate that would apply to it, with no later rate in force, has no rate (due n/a).
ALTER TABLE rate ADD COLUMN to_date DATE;

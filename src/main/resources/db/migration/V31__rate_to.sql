-- A rate can carry a to-date: it applies through that date (NULL: until a later rate starts).
ALTER TABLE rate ADD COLUMN to_date DATE;

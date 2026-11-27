-- A rate can carry a from-date: a grade may have several rates, one per from-date. A rate with no
-- from-date (null) applies from the beginning of time. A claim uses its grade's rate whose from-date is
-- the latest one on or before the claim's date; with none, its due is n/a. Setting a rate for a grade
-- and from-date that already exist replaces it (at most one row per sheet, grade and from-date,
-- the null from-date included; the server keeps this).
ALTER TABLE rate DROP PRIMARY KEY;
ALTER TABLE rate ADD COLUMN from_date DATE;
CREATE INDEX rate_sheet_grade ON rate (sheet_id, grade, from_date);

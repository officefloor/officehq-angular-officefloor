-- A rate may carry a from-date: a grade may have several rates, one per from-date, and a claim uses
-- the one whose from-date is the latest on or before its date. A NULL from-date applies from the
-- beginning of time. A grade has at most one rate per from-date (NULL included).
ALTER TABLE rate DROP PRIMARY KEY;
ALTER TABLE rate ADD COLUMN from_date DATE;
ALTER TABLE rate ADD CONSTRAINT rate_grade_from UNIQUE NULLS NOT DISTINCT (sheet_id, grade, from_date);

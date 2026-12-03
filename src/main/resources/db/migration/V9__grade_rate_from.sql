-- A rate may carry a from-date: a grade may have several rates, one per from-date. A claim uses the
-- rate whose from-date is the latest on or before its date; a null from-date applies from the
-- beginning of time. Setting a rate for a grade and from-date that already exist replaces it.
ALTER TABLE grade_rate DROP PRIMARY KEY;
ALTER TABLE grade_rate ADD COLUMN from_date DATE;
CREATE INDEX grade_rate_sheet ON grade_rate (sheet_id, grade, from_date);

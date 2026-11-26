-- A rate can carry a from-date: a grade may have several rates, one per from-date. A rate with no
-- from-date (NULL) applies from the beginning of time; at most one such rate per grade (kept by the store).
ALTER TABLE grade_rate DROP PRIMARY KEY;
ALTER TABLE grade_rate ADD COLUMN from_date DATE;
CREATE INDEX grade_rate_sheet ON grade_rate (sheet_id, grade, from_date);

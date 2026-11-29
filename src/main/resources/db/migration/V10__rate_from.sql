-- A rate can carry a from-date: a grade may have several rates on a sheet, one per from-date. A rate
-- with no from-date (null) applies from the beginning of time. A claim uses the rate whose from-date
-- is the latest one on or before the claim's date. Setting a rate for a grade and from-date that
-- already exist replaces it.
ALTER TABLE rate DROP PRIMARY KEY;
ALTER TABLE rate ADD COLUMN from_date DATE;
CREATE INDEX rate_sheet_grade ON rate (sheet_id, grade, from_date);

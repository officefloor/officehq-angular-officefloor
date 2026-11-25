-- A rate may carry a from-date: it applies to claims dated on or after it, until a later from-date of the
-- same grade. A rate with no from-date (NULL) applies from the beginning of time. A grade may now have
-- several rates, one per from-date; from_key (the from-date, or 0001-01-01 for none) keeps them unique.
ALTER TABLE rate ADD COLUMN from_date DATE;
ALTER TABLE rate ADD COLUMN from_key DATE GENERATED ALWAYS AS (COALESCE(from_date, DATE '0001-01-01'));
ALTER TABLE rate DROP PRIMARY KEY;
ALTER TABLE rate ADD CONSTRAINT rate_grade_from UNIQUE (sheet_id, grade, from_key);

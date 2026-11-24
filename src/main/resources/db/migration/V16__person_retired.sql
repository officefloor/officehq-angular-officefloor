-- A person can be retired from a date. A person with a date set counts as retired at once, whatever
-- the date; no claim dated after it can be added to them (or moved there by an edit).
ALTER TABLE person ADD COLUMN retired_from DATE;

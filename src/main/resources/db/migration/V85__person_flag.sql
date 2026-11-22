-- A steward can flag a person with a reason until a date. While the sheet's today is on or before that date the
-- reason shows on the person, and only a steward may open a claim of theirs; after it the flag has no effect.
ALTER TABLE person ADD COLUMN flag_reason VARCHAR(500);
ALTER TABLE person ADD COLUMN flag_until DATE;

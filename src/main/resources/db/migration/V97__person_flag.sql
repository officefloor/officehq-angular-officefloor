-- A steward's flag on a person: a reason and an until-date (inclusive). While the sheet's today is on or before it,
-- the row shows the reason and only a steward may open a claim of that person; after it the flag has no effect.
ALTER TABLE person ADD COLUMN flag_reason VARCHAR(500);
ALTER TABLE person ADD COLUMN flag_until DATE;

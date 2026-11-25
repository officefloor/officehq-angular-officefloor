-- A steward's flag on a person: its reason and until-date (inclusive). While the sheet's today is on
-- or before flag_until, only a steward may open a claim of the person. NULL: never flagged.
ALTER TABLE person ADD COLUMN flag_reason VARCHAR(500);
ALTER TABLE person ADD COLUMN flag_until DATE;

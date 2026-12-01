-- A person's flag, set by a steward: its reason and its until-date (null: never flagged). A later flag replaces
-- it. While the sheet's today is on or before the until-date, only a steward may open a claim of the person.
ALTER TABLE person ADD COLUMN flag_reason VARCHAR(200);
ALTER TABLE person ADD COLUMN flag_until DATE;

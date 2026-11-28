-- A steward's flag on a person: a reason, in force while the sheet's today is on or before its
-- until-date (null: never flagged). A new flag replaces the last.
ALTER TABLE person ADD COLUMN flag_reason VARCHAR(500);
ALTER TABLE person ADD COLUMN flag_until DATE;

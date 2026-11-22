-- A person's place in the sheet's list (smallest first); new people go to the end, and the up and down buttons swap
-- a person with the one above or below. Every list and action in list order follows it.
ALTER TABLE person ADD COLUMN position BIGINT;
UPDATE person p SET position = (SELECT COUNT(*) FROM person q WHERE q.sheet_id = p.sheet_id AND q.id <= p.id);
ALTER TABLE person ALTER COLUMN position SET NOT NULL;
CREATE INDEX person_sheet_position ON person(sheet_id, position);

-- A person's place in the sheet's list: people are listed by position (lowest first). Existing
-- people keep the order they were added in; a person merged away keeps the position they had.
ALTER TABLE person ADD COLUMN position BIGINT;
UPDATE person SET position = id;
ALTER TABLE person ALTER COLUMN position SET NOT NULL;
ALTER TABLE person_merged ADD COLUMN position BIGINT;
UPDATE person_merged SET position = id;

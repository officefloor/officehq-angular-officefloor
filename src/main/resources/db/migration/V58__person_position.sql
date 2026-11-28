-- A person's place in the sheet's list: people are listed by position (then id). A new person takes
-- the sheet's next position (the end of the list); moving a person up or down swaps their position with
-- the person listed next to them.
ALTER TABLE person ADD COLUMN position BIGINT;
UPDATE person SET position = id;
ALTER TABLE person ALTER COLUMN position SET NOT NULL;
CREATE INDEX person_position ON person (sheet_id, position);

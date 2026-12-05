-- A person's position in the sheet's list (lowest first). Existing people keep the order they were added in;
-- a new person goes to the end; moving a person up or down swaps positions with the neighbour.
ALTER TABLE person ADD COLUMN list_position BIGINT;
UPDATE person SET list_position = id;
ALTER TABLE person ALTER COLUMN list_position SET NOT NULL;
CREATE INDEX person_sheet_position ON person (sheet_id, list_position, id);

-- A person's position in the sheet's list (ascending list_pos). Up and down swap two neighbours' positions;
-- a new person goes to the end. Existing people keep the order they were added in.
ALTER TABLE person ADD COLUMN list_pos BIGINT;
UPDATE person SET list_pos = id;
ALTER TABLE person ALTER COLUMN list_pos SET NOT NULL;
ALTER TABLE ASOF.person ADD COLUMN list_pos BIGINT;

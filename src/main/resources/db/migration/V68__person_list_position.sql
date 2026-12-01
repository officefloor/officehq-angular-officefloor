-- Where a person stands in their sheet's list: people are listed by this key, lowest first. A new person
-- takes the next value, so goes to the end (as does a person transferred in); moving a person up or down
-- swaps their key with their neighbour's.
CREATE SEQUENCE person_position_seq START WITH 1;
ALTER TABLE person ADD COLUMN list_position BIGINT;
UPDATE person SET list_position = id;
ALTER SEQUENCE person_position_seq RESTART WITH 1000000000;
ALTER TABLE person ALTER COLUMN list_position SET DEFAULT NEXT VALUE FOR person_position_seq;
ALTER TABLE person ALTER COLUMN list_position SET NOT NULL;

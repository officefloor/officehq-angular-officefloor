-- A person's place in the sheet's list: people are listed by list_pos, lowest first. A new person takes the
-- next value, so goes to the end; moving a person up or down swaps list_pos with their neighbour.
CREATE SEQUENCE person_list_pos_seq START WITH 1;
ALTER TABLE person ADD COLUMN list_pos BIGINT DEFAULT NEXT VALUE FOR person_list_pos_seq NOT NULL;

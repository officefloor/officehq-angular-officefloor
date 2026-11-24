-- People have a position in the list: the list is ordered by list_pos (then id). New people go to
-- the end; moving a person up or down swaps list_pos with their neighbour.
ALTER TABLE person ADD COLUMN list_pos BIGINT;
UPDATE person SET list_pos = id;

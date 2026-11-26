-- People have a position in the list: listed by COALESCE(list_position, id), then id. A new person has none, so goes to
-- the end; moving a person up or down swaps their position with the neighbour's.
ALTER TABLE person ADD COLUMN list_position BIGINT;

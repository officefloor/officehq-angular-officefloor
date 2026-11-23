-- A person's place in the sheet's list: people are listed by position (then id). Existing people keep
-- the order they were added; a new person goes to the end.
ALTER TABLE person ADD COLUMN position BIGINT NOT NULL DEFAULT 0;
UPDATE person SET position = id;

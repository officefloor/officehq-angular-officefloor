-- Each save of a person bumps its version, so an editor can tell whether someone else has saved
-- the person since it loaded them.
ALTER TABLE person ADD COLUMN version BIGINT DEFAULT 1 NOT NULL;

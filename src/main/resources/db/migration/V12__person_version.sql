-- A person's version: raised by one on each save of an edit, so an editor that loaded an older
-- version is refused instead of overwriting a change saved in the meantime.
ALTER TABLE person ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

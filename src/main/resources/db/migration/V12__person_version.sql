-- A person's version: raised by one each time the person is edited, so an editor that loaded an
-- older version can be refused instead of overwriting someone else's change.
ALTER TABLE person ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

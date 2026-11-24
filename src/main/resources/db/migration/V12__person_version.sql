-- A person's version: starts at 0 and goes up by one on every saved edit, so an editor that loaded
-- an older version is refused instead of overwriting someone else's change.
ALTER TABLE person ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

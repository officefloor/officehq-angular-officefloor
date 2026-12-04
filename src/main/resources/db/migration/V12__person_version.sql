-- The version of a person: bumped on every edit, so an edit made from a stale copy is refused.
ALTER TABLE person ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

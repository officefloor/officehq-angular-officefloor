-- A person's version: raised by one on every change, so an edit made from a stale copy is refused.
ALTER TABLE person ADD COLUMN version BIGINT DEFAULT 0 NOT NULL;

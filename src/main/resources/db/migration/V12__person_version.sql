-- The version of each person: starts at 1 and goes up by one on every saved edit. An edit names the
-- version it was made from, and is refused when the person has been saved since.
ALTER TABLE person ADD COLUMN version BIGINT NOT NULL DEFAULT 1;

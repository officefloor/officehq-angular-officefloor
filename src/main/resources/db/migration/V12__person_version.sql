-- The version of a person, raised by every edit: an editor saving a version someone else has since
-- replaced is refused.
ALTER TABLE person ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

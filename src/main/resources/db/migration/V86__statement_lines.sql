-- A statement brought over by a merge into a person who already had statements of their own: it shows among
-- their statement lines (by date) but is never their last one, so cancelling takes their own last one.
ALTER TABLE person_statement ADD COLUMN brought BOOLEAN NOT NULL DEFAULT FALSE;

-- A person's own terms (whole days a claim of theirs is due by after its date); null: none, the
-- terms of their grade or the sheet's apply.
ALTER TABLE person ADD COLUMN terms INT;

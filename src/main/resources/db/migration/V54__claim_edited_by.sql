-- The user who last edited the claim (claim form or amount entry); null when never edited.
ALTER TABLE claim ADD COLUMN edited_by VARCHAR(255);

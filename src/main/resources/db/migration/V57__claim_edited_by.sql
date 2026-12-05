-- The user who last edited the claim (through the claim form or the row's amount entry); NULL while it has
-- never been edited. Like its opener, that user may not settle or approve it (four eyes).
ALTER TABLE claim ADD COLUMN edited_by VARCHAR(100);

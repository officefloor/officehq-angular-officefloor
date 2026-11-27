-- Who last edited a claim (through the claim form or the row's amount entry); NULL for a claim never edited.
-- Like its opener, that user may not settle or approve it.
ALTER TABLE claim ADD COLUMN edited_by VARCHAR(200);
ALTER TABLE ASOF.claim ADD COLUMN edited_by VARCHAR(200);

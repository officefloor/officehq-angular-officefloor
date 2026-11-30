-- Who last edited a claim (through the claim form or the row's amount entry). NULL when never edited.
-- Like its opener, that user cannot settle or approve it.
ALTER TABLE claim ADD COLUMN edited_by VARCHAR(255);

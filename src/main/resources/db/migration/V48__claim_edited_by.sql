-- Who last edited a claim (through the claim form or the row's amount entry): the signed-in user's name at
-- that moment. Null for a claim never edited. Like its opener, that user may not settle or approve it (four eyes).
ALTER TABLE claim ADD COLUMN edited_by VARCHAR(200);

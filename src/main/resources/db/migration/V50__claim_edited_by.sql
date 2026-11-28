-- The user who last saved an edit to a claim (claim form or row amount entry); null until it is edited.
-- Like its opener, that user cannot settle or approve the claim.
ALTER TABLE claim ADD COLUMN edited_by VARCHAR(200);

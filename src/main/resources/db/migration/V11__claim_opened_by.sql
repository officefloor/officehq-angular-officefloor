-- Who opened a claim: the signed-in user who opened it. NULL for a draft. That user cannot settle it.
ALTER TABLE claim ADD COLUMN opened_by VARCHAR(255);

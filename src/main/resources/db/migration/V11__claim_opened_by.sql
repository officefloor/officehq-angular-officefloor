-- Who opened a claim: the signed-in name that moved it from DRAFT to OPEN. NULL while a draft (and
-- for a claim voided as a draft); kept once set. The user who opened a claim cannot settle it.
ALTER TABLE claim ADD COLUMN opened_by VARCHAR(200);

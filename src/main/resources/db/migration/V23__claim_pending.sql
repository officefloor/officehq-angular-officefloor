-- A claim a clerk settles above the clerk limit goes to PENDING until a steward approves it (SETTLED)
-- or rejects it (back to OPEN). PENDING counts as open in every total.
ALTER TABLE claim DROP CONSTRAINT claim_status_check;
ALTER TABLE claim ADD CONSTRAINT claim_status_check CHECK (status IN ('DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID'));

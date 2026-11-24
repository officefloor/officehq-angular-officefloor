-- A clerk's settle above the clerk limit leaves the claim PENDING until a steward approves it
-- (SETTLED) or rejects it (back to OPEN). PENDING counts like OPEN.
ALTER TABLE claim DROP CONSTRAINT claim_status_check;
ALTER TABLE claim ADD CONSTRAINT claim_status_check CHECK (status IN ('DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID'));

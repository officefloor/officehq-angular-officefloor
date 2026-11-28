-- A claim whose due is above the review threshold in force on its date goes to REVIEW when opened
-- (unnumbered, counted in no total); a steward's review makes it OPEN and numbers it.
ALTER TABLE claim DROP CONSTRAINT claim_status_known;
ALTER TABLE claim ADD CONSTRAINT claim_status_known CHECK (status IN ('DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'DELETED', 'REVIEW'));

-- A claim whose due is above the sheet's review threshold (dated setting 'review-threshold', cents)
-- goes to REVIEW when opened: unnumbered and counted in no total until a steward reviews it (OPEN).
ALTER TABLE claim DROP CONSTRAINT claim_status_check;
ALTER TABLE claim ADD CONSTRAINT claim_status_check CHECK (status IN ('DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'DELETED', 'REVIEW'));

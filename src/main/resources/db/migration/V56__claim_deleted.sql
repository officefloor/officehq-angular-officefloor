-- A DRAFT claim can be deleted: DELETED counts nowhere and can be restored to DRAFT on the sheet's
-- today it was deleted.
ALTER TABLE claim DROP CONSTRAINT claim_status_known;
ALTER TABLE claim ADD CONSTRAINT claim_status_known CHECK (status IN ('DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'DELETED'));

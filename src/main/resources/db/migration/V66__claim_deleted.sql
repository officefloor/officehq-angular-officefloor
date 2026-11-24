-- A DRAFT claim can be deleted (DELETED): it counts nowhere and can only be restored to DRAFT on the
-- same sheet-today it was deleted.
ALTER TABLE claim DROP CONSTRAINT claim_status_check;
ALTER TABLE claim ADD CONSTRAINT claim_status_check CHECK (status IN ('DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'DELETED'));

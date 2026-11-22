-- A DRAFT claim may be deleted (DELETED, counted nowhere) and, on the same sheet-today, restored to DRAFT.
ALTER TABLE claim DROP CONSTRAINT claim_status_check;
ALTER TABLE claim ADD CONSTRAINT claim_status_check CHECK (status IN ('DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'DELETED'));

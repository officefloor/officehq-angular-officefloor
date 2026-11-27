-- The last sheet-today a reminder was written for a claim (NULL = never reminded).
ALTER TABLE claim ADD COLUMN reminded_on DATE;
ALTER TABLE ASOF.claim ADD COLUMN reminded_on DATE;

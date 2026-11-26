-- The last sheet-today a reminder was written for the claim (OPEN or PENDING, once per sheet-today); NULL when never.
ALTER TABLE claim ADD COLUMN reminded DATE;

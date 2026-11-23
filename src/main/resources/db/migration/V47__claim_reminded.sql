-- The last sheet-today a reminder was written for the claim (OPEN or PENDING then). Null: never reminded.
ALTER TABLE claim ADD COLUMN reminded_on DATE;

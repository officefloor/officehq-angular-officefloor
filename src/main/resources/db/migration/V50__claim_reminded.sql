-- A claim's reminded date: the sheet's today on the last day a reminder was written for it (null when never
-- reminded). An OPEN or PENDING claim can be reminded once per sheet-today.
ALTER TABLE claim ADD COLUMN reminded DATE;

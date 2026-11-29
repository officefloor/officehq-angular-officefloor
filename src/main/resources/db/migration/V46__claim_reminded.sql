-- An open or pending claim can be reminded once per sheet-today: the last day a reminder was written
-- (null when never reminded).
ALTER TABLE claim ADD COLUMN reminded_on DATE;

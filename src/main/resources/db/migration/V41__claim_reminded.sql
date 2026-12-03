-- An OPEN or PENDING claim may be reminded, at most once per sheet's today. reminded_on: the sheet's
-- today when a reminder was last written for it. Null: never reminded.
ALTER TABLE claim ADD COLUMN reminded_on DATE;

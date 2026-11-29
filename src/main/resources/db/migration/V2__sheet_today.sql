-- A sheet's "today": the date every date-dependent decision and default on the sheet uses, never
-- the real clock. It starts as the real date when the sheet is created and can be changed.
ALTER TABLE sheet ADD COLUMN today DATE;
UPDATE sheet SET today = CURRENT_DATE WHERE today IS NULL;
ALTER TABLE sheet ALTER COLUMN today SET NOT NULL;

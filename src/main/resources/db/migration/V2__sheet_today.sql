-- The sheet's "today": the date every date-dependent decision and default date in the sheet uses.
-- Set to the real date when the sheet is created, then changed only from the screen.
ALTER TABLE sheet ADD COLUMN today DATE;
UPDATE sheet SET today = CAST(created_at AS DATE) WHERE today IS NULL;
ALTER TABLE sheet ALTER COLUMN today SET NOT NULL;

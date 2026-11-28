-- Who holds a claim's editor lock (null: no one). Taken by the edit button, released by a save, a
-- cancel, or a change of the sheet's today.
ALTER TABLE claim ADD COLUMN locked_by VARCHAR(200);

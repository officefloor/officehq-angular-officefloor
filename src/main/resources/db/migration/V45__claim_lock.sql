-- The user whose open editor locks a claim (NULL = not locked). Released when the editor is saved or
-- cancelled, or when the sheet's today changes.
ALTER TABLE claim ADD COLUMN locked_by VARCHAR(200);

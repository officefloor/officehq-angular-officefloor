-- Opening a claim's editor locks the claim for other users until the editor is saved or cancelled, or the sheet's
-- today changes: locked_by is the user holding the lock, null when the claim is not locked.
ALTER TABLE claim ADD COLUMN locked_by VARCHAR(200);

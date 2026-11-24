-- Who holds the claim's editor open: the claim is locked for every other user until that user saves
-- or cancels it, or the sheet's today changes. NULL when no one does.
ALTER TABLE claim ADD COLUMN locked_by VARCHAR(200);

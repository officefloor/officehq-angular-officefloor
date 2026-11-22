-- The user whose open editor locks the claim for everyone else; null when no one is editing it.
-- Released when the editor is saved or cancelled, and for every claim of the sheet when its today changes.
ALTER TABLE claim ADD COLUMN locked_by VARCHAR(250);

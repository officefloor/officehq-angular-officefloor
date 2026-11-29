-- The signed-in user whose open editor locks the claim for everyone else; null when no editor is
-- open. Released when the editor is saved or cancelled, and for every claim of the sheet when the
-- sheet's today changes.
ALTER TABLE claim ADD COLUMN locked_by VARCHAR(200);

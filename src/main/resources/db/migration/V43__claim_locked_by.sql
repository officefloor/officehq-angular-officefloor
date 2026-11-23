-- The user whose open claim editor locks the claim for everyone else: set when the editor is opened
-- (edit button), cleared when it is saved or cancelled, and for every claim of the sheet when the
-- sheet's today changes. Null when not locked.
ALTER TABLE claim ADD COLUMN locked_by VARCHAR(255);

-- The terms (business days) a claim's due-by was fixed with, kept so the due-by can be worked out again when a holiday
-- is added. NULL for a claim from before this was kept: its terms are then the business days from its date to its due-by.
ALTER TABLE claim ADD COLUMN due_terms INT;

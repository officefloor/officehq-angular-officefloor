-- The terms (business days) a claim's due-by was fixed with; null for a claim fixed before this column,
-- whose terms are then recovered by counting the business days from its date to its due-by.
ALTER TABLE claim ADD COLUMN due_terms INT;

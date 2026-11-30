-- The terms (business days) a claim's due-by was fixed with when it was created, so a later re-fix (a holiday
-- added) keeps them even after the claim's date was edited. Null for claims fixed before this was recorded: their
-- terms are worked out from their date and due-by.
ALTER TABLE claim ADD COLUMN due_terms INT;

-- An OPEN claim can be deferred to a date after the sheet's today. Until the sheet's today reaches that date
-- the claim counts in no total, is not overdue, cannot be settled and is left unbound by a statement.
-- NULL = never deferred.
ALTER TABLE claim ADD COLUMN deferred_until DATE;

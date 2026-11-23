-- A claim's deferral: an OPEN claim deferred until a date after the sheet's today counts in no
-- total, is not overdue, cannot be settled and is left unbound by a statement until the sheet's
-- today reaches that date. Null: never deferred.
ALTER TABLE claim ADD COLUMN deferred_until DATE;

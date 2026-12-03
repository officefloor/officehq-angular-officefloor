-- An OPEN claim may be deferred to a date after the sheet's today. Until the sheet's today reaches that
-- date the claim counts in no total, is not overdue, cannot be settled and is not bound by a statement;
-- from that day on it is an OPEN claim like any other. Null: never deferred.
ALTER TABLE claim ADD COLUMN deferred_until DATE;

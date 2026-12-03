-- A due-by a steward set directly on a claim: it stays as set, so a holiday added later does not work it out
-- again. Overdue, the late charge, grace and the claim's period follow the due_by column as before.
ALTER TABLE claim ADD COLUMN due_by_set BOOLEAN NOT NULL DEFAULT FALSE;

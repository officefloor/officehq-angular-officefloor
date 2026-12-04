-- A due-by a steward set directly on a claim: it stays as set (a holiday added later does not move it).
ALTER TABLE claim ADD COLUMN due_by_set BOOLEAN DEFAULT FALSE NOT NULL;

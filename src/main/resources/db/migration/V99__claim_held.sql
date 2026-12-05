-- Whether the claim is held: while OPEN or PENDING and not bound by a statement, a held claim counts in no live
-- total (as a held person's claims do).
ALTER TABLE claim ADD COLUMN held BOOLEAN DEFAULT FALSE NOT NULL;

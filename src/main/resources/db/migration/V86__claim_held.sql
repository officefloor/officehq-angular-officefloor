-- Whether the claim is held: while held, an OPEN or PENDING claim not bound by a statement counts in no
-- live total (as a held person's claims do). Toggled on an OPEN or PENDING claim only.
ALTER TABLE claim ADD COLUMN held BOOLEAN NOT NULL DEFAULT FALSE;

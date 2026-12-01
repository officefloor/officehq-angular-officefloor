-- A held claim: an OPEN or PENDING claim put on hold by a toggle on the claim. While held (and unbound by a
-- statement) it counts in no live total, as a held person's claims do; a figure bound by a statement stays in.
ALTER TABLE claim ADD COLUMN held BOOLEAN NOT NULL DEFAULT FALSE;

-- Whether the claim is held: while held it leaves every live total as a held person's claims do
-- (a figure bound by a statement stays in).
ALTER TABLE claim ADD COLUMN held BOOLEAN NOT NULL DEFAULT FALSE;

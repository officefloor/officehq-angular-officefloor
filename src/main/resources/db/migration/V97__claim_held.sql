-- Whether an OPEN or PENDING claim is held: a held claim, unless a statement binds it, counts in no
-- live total (as a claim dated within its person's hold).
ALTER TABLE claim ADD COLUMN held BOOLEAN DEFAULT FALSE NOT NULL;

-- An open or pending claim may be held (and released): while held, it counts in no live total unless a
-- statement binds its figure, as a held person's claims do.
ALTER TABLE claim ADD COLUMN held BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE claim_history ADD COLUMN held BOOLEAN DEFAULT FALSE NOT NULL;

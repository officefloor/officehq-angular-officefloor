-- A claim may itself be held (toggled on an OPEN or PENDING claim): while held and not bound by a
-- statement it counts in no live total, exactly as a held person's claims.
ALTER TABLE claim ADD COLUMN held BOOLEAN DEFAULT FALSE NOT NULL;

-- An OPEN or PENDING claim can be held (and released): a held claim leaves the live totals as a held person's
-- claims do, unless a statement bound its figure.
ALTER TABLE claim ADD COLUMN held BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE ASOF.claim ADD COLUMN held BOOLEAN DEFAULT FALSE NOT NULL;

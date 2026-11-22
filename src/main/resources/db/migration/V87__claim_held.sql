-- An OPEN or PENDING claim can be held and released: while held (and not bound by a statement) it counts in no live
-- total, exactly as an open claim dated within one of its person's holds.
ALTER TABLE claim ADD COLUMN held BOOLEAN DEFAULT FALSE NOT NULL;

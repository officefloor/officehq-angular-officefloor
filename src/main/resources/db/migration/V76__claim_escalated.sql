-- A reminder escalates a claim at most once ever. escalated: true once an ESCALATE line was written for it.
ALTER TABLE claim ADD COLUMN escalated BOOLEAN DEFAULT FALSE NOT NULL;

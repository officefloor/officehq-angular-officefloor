-- The escalation gap (whole days; NULL = off; not dated): reminding a claim whose previous reminder was at least
-- this many days before the sheet's today escalates it, once per claim ever.
ALTER TABLE sheet ADD COLUMN escalate_after INT;
ALTER TABLE ASOF.sheet ADD COLUMN escalate_after INT;
-- Whether a claim has been escalated (it is escalated at most once).
ALTER TABLE claim ADD COLUMN escalated BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE ASOF.claim ADD COLUMN escalated BOOLEAN DEFAULT FALSE NOT NULL;

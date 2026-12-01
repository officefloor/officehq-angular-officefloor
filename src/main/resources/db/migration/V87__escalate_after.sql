-- Escalation gap: while set, reminding a claim whose previous reminder was at least this many days before the
-- sheet's today escalates it (ESCALATE), once per claim ever. Not dated; NULL (blank) is off.
ALTER TABLE sheet ADD COLUMN escalate_after INT;
-- Whether a claim has been escalated: a claim escalates at most once.
ALTER TABLE claim ADD COLUMN escalated BOOLEAN NOT NULL DEFAULT FALSE;

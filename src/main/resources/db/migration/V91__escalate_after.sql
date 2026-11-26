-- The sheet's escalation gap: a whole number of days, NULL when off. Not dated. Reminding a claim whose previous
-- reminder was at least that many days before the sheet's today escalates it (once per claim ever).
ALTER TABLE sheet ADD COLUMN escalate_after INTEGER;
-- Whether the claim has been escalated (an ESCALATE audit line written); at most once per claim.
ALTER TABLE claim ADD COLUMN escalated BOOLEAN DEFAULT FALSE NOT NULL;

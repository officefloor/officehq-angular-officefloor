-- The sheet's escalation gap in whole days (null: off). Not dated. Reminding a claim whose previous
-- reminder was at least that many days before the sheet's today escalates it, once per claim ever.
ALTER TABLE sheet ADD COLUMN escalate_after INTEGER;
-- Whether the claim has been escalated (once per claim ever).
ALTER TABLE claim ADD COLUMN escalated BOOLEAN NOT NULL DEFAULT FALSE;

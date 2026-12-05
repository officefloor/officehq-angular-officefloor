-- Escalation gap (days; NULL: off, not dated): reminding a claim whose previous reminder was at least that many
-- days before the sheet's today escalates it, once per claim ever (claim.escalated records that it has been).
ALTER TABLE sheet ADD COLUMN escalate_after_days INT;
ALTER TABLE claim ADD COLUMN escalated BOOLEAN DEFAULT FALSE NOT NULL;

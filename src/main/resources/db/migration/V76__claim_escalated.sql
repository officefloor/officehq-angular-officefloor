-- Whether the claim was ever escalated by a reminder (escalate-after): a claim escalates once ever.
ALTER TABLE claim ADD COLUMN escalated BOOLEAN NOT NULL DEFAULT FALSE;

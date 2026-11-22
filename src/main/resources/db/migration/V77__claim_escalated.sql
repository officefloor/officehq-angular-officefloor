-- Whether reminding the claim has escalated it (its previous reminder was at least the sheet's escalate-after
-- days before the sheet's today); a claim escalates at most once, ever.
ALTER TABLE claim ADD COLUMN escalated BOOLEAN DEFAULT FALSE NOT NULL;

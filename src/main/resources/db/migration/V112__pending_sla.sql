-- The sheet's pending SLA in whole days (null: none). Not dated. A PENDING claim whose pending day
-- plus the SLA is before the sheet's today is pending-late.
ALTER TABLE sheet ADD COLUMN pending_sla INTEGER;
-- The sheet's today when the claim last went to PENDING (null: never).
ALTER TABLE claim ADD COLUMN pending_day DATE;

-- Pending SLA (days; NULL: none, not dated): a PENDING claim whose pending day (the sheet's today when it last went
-- to PENDING, from its status log) plus these days is before the sheet's today is pending-late.
ALTER TABLE sheet ADD COLUMN pending_sla_days INT;

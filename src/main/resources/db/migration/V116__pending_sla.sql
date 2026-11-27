-- The pending SLA (whole days; NULL = none; not dated): a PENDING claim whose pending day plus it is before the
-- sheet's today is late pending.
ALTER TABLE sheet ADD COLUMN pending_sla INT;
ALTER TABLE ASOF.sheet ADD COLUMN pending_sla INT;
-- The sheet's today when a claim last went to PENDING (NULL when it never did).
ALTER TABLE claim ADD COLUMN pending_day DATE;
ALTER TABLE ASOF.claim ADD COLUMN pending_day DATE;

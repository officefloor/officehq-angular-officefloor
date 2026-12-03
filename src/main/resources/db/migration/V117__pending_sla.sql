-- The pending SLA: whole days a claim may stay in PENDING past its pending day (the sheet's today when it last
-- went to PENDING) before it shows as pending-late. Not dated; NULL (blank) is none.
ALTER TABLE sheet ADD COLUMN pending_sla INT;

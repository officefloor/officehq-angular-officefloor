-- A claim a clerk settles above the clerk limit waits as PENDING for a steward: approved it becomes
-- SETTLED, rejected it goes back to OPEN. A PENDING claim counts like an OPEN one but is not bound
-- by a statement (it shows its live figure); its stated flag is kept for when it is rejected.
ALTER TABLE claim DROP CONSTRAINT claim_status_known;
ALTER TABLE claim ADD CONSTRAINT claim_status_known CHECK (status IN ('DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID'));

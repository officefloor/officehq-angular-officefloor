-- A closed period can be reopened by a steward: it is open again (closed_total cleared, so its
-- due-total is live) and the name that last reopened it is kept.
ALTER TABLE period ADD COLUMN reopened_by VARCHAR(200);

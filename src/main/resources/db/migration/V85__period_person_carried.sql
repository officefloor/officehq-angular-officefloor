-- When a period is closed or soft-closed, each person's carried figure for it is fixed too (NULL = fixed before
-- this column existed: the carried figure stays live). Reopening removes the rows, so it is live again.
ALTER TABLE period_person_total ADD COLUMN carried DECIMAL(14,2);
ALTER TABLE ASOF.period_person_total ADD COLUMN carried DECIMAL(14,2);

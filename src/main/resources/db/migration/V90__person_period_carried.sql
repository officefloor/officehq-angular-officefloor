-- Each person's carried figure for a period, fixed (with their due-total for it) when the period is closed or
-- soft-closed; reopening removes the row, so it is live again. Null on rows fixed before this: shown live.
ALTER TABLE person_period_due ADD COLUMN carried DECIMAL(19, 2);

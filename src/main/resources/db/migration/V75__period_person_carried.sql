-- Each person's carried figure for a closed or soft-closed period, fixed with their due-total when the
-- period was closed (null for a row fixed before carried figures were kept). Removed on reopen.
ALTER TABLE period_person_total ADD COLUMN carried DECIMAL(14, 2);

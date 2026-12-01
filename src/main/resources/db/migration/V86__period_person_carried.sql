-- Each person's carried figure for a period, fixed when the period is closed or soft-closed
-- (null for a period fixed before carried figures were kept).
ALTER TABLE period_person_total ADD COLUMN carried DECIMAL(19, 2);

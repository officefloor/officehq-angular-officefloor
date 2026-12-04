-- Closing (or soft-closing) a period also fixes each person's carried figure for it (the dues of their
-- counted claims belonging to an earlier period and still OPEN or PENDING at its end, two decimals).
-- Reopening removes it with the row. NULL: not fixed (a period closed before this was kept), shown live.
ALTER TABLE period_person_total ADD COLUMN carried DECIMAL(19, 2);

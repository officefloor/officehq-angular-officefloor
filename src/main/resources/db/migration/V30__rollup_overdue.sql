-- The overdue-total the audit last reported for each person: the sum of the figures (with late charge) of
-- their counting claims that are open or pending with a due-by before the sheet's today.
ALTER TABLE rollup ADD COLUMN overdue_total DECIMAL(14, 2) NOT NULL DEFAULT 0;

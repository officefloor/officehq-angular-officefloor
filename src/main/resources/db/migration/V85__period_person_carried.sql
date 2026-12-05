-- Closing or soft-closing a period also fixes each person's carried figure for it (in cents) at that moment;
-- reopening clears it with the due-totals. A person with no row for a closed period shows 0.00.
ALTER TABLE period_person_total ADD COLUMN carried_cents BIGINT NOT NULL DEFAULT 0;

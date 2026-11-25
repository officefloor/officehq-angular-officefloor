-- Each person's carried figure for a closed or soft-closed period, fixed (in cents) when the period
-- was closed, alongside their due-total for it. Dropped with the row when the period is reopened.
ALTER TABLE period_person_total ADD COLUMN carried_cents BIGINT DEFAULT 0 NOT NULL;

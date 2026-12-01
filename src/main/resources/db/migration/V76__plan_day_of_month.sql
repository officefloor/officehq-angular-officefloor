-- A plan may instead run monthly on a day of the month (1 to 31): its plan dates are that day in every month from
-- the start's month (a day beyond the month's length falling on its last day), dates before the start left out.
-- A monthly plan has day_of_month set and every_days NULL; an interval plan has every_days set and day_of_month NULL.
ALTER TABLE plan ALTER COLUMN every_days SET NULL;
ALTER TABLE plan ADD COLUMN day_of_month INT;

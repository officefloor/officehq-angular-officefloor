-- A plan runs either every N days (every_days) or monthly on a day of the month (day_of_month, 1 to 31): exactly one is set.
ALTER TABLE plan ALTER COLUMN every_days SET NULL;
ALTER TABLE plan ADD COLUMN day_of_month INT NULL CHECK (day_of_month BETWEEN 1 AND 31);

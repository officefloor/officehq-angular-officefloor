-- A plan may instead run monthly on a day of the month (1 to 31): every_days is then null and month_day set.
ALTER TABLE plan ALTER COLUMN every_days SET NULL;
ALTER TABLE plan ADD COLUMN month_day INT;

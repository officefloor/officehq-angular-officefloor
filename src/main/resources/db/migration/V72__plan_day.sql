-- A plan may instead run monthly on a day of the month (1 to 31): day_of_month holds that day, and
-- every_days is then 0. A plan running every N days keeps day_of_month NULL.
ALTER TABLE sheet_plan ADD COLUMN day_of_month INT;

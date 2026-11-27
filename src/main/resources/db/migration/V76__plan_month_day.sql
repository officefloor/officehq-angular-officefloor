-- A plan may run monthly on a day of the month (1 to 31) instead of every N days: month_day holds that day
-- (NULL = the plan runs every every_days days; a monthly plan has every_days 0).
ALTER TABLE person_plan ADD COLUMN month_day INT;
ALTER TABLE ASOF.person_plan ADD COLUMN month_day INT;

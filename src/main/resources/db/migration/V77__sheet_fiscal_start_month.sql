-- The fiscal year start month (1 to 12; NULL = 1; not dated): a fiscal year is named FY<yyyy> by the calendar year
-- its first day falls in.
ALTER TABLE sheet ADD COLUMN fiscal_start_month INT;
ALTER TABLE ASOF.sheet ADD COLUMN fiscal_start_month INT;

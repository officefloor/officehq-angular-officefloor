-- The fiscal year start month (1 to 12): a fiscal year runs twelve months from the first day of
-- this month and is named FY<yyyy> by the calendar year its first day falls in. Not dated; 1 unless set.
ALTER TABLE sheet ADD COLUMN fiscal_start_month INT NOT NULL DEFAULT 1;

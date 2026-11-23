-- Fiscal year start month (1 to 12): a fiscal year runs from the first of this month for twelve
-- months, named FY<yyyy> by the calendar year its first day falls in. Null: 1 (January). Not dated.
ALTER TABLE sheet ADD COLUMN fiscal_start_month INT;

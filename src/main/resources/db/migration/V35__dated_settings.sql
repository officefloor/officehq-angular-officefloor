-- Dated settings: the floor, the late percent, the terms (the sheet's, key 'terms', and each grade's, 'terms-<grade>'),
-- the clerk limit and the cap are recorded per from-date. The value in force on a date is the one with the latest
-- from-date on or before it; before every from-date the starting value applies (floor 1.00, late-pct 0.00, terms 14;
-- none for the others). A NULL value records "none" (no clerk limit, no cap, a grade on the sheet's terms).
CREATE TABLE sheet_setting (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    setting_key VARCHAR(40) NOT NULL,
    from_date DATE NOT NULL,
    setting_value DECIMAL(19, 2),
    CONSTRAINT sheet_setting_key PRIMARY KEY (sheet_id, setting_key, from_date)
);
-- The values already set keep applying to every date.
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'floor', DATE '0001-01-01', floor FROM sheet WHERE floor <> 1.00;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'late-pct', DATE '0001-01-01', late_pct FROM sheet WHERE late_pct <> 0.00;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'terms', DATE '0001-01-01', terms FROM sheet WHERE terms <> 14;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'clerk-limit', DATE '0001-01-01', clerk_limit FROM sheet WHERE clerk_limit IS NOT NULL;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'cap', DATE '0001-01-01', cap FROM sheet WHERE cap IS NOT NULL;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT sheet_id, 'terms-' || grade, DATE '0001-01-01', terms FROM sheet_grade_terms;
ALTER TABLE sheet DROP COLUMN floor;
ALTER TABLE sheet DROP COLUMN late_pct;
ALTER TABLE sheet DROP COLUMN terms;
ALTER TABLE sheet DROP COLUMN clerk_limit;
ALTER TABLE sheet DROP COLUMN cap;
DROP TABLE sheet_grade_terms;

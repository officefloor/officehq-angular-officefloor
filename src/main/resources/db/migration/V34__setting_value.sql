-- Settings that carry a figure are dated: each value is recorded from a from-date and is in force from it
-- until the next from-date of the same key. Keys: floor (cents), late-pct (hundredths of a percent),
-- terms (days), terms-<grade> (days; null: none, the grade uses the sheet's terms), clerk-limit (cents; null:
-- no limit), cap (cents; null: none). Before every from-date a key has its starting value (floor 1.00,
-- late percent 0.00, terms 14; none for the rest).
CREATE TABLE setting_value (
    sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id),
    setting_key VARCHAR(40)  NOT NULL,
    from_date   DATE         NOT NULL,
    value_num   BIGINT,
    PRIMARY KEY (sheet_id, setting_key, from_date)
);
-- The values already set were in force from the start.
INSERT INTO setting_value (sheet_id, setting_key, from_date, value_num)
    SELECT id, 'floor', DATE '0001-01-01', floor_cents FROM sheet WHERE floor_cents IS NOT NULL;
INSERT INTO setting_value (sheet_id, setting_key, from_date, value_num)
    SELECT id, 'late-pct', DATE '0001-01-01', late_pct_bp FROM sheet WHERE late_pct_bp IS NOT NULL;
INSERT INTO setting_value (sheet_id, setting_key, from_date, value_num)
    SELECT id, 'terms', DATE '0001-01-01', terms_days FROM sheet WHERE terms_days IS NOT NULL;
INSERT INTO setting_value (sheet_id, setting_key, from_date, value_num)
    SELECT id, 'clerk-limit', DATE '0001-01-01', clerk_limit_cents FROM sheet WHERE clerk_limit_cents IS NOT NULL;
INSERT INTO setting_value (sheet_id, setting_key, from_date, value_num)
    SELECT id, 'cap', DATE '0001-01-01', cap_cents FROM sheet WHERE cap_cents IS NOT NULL;
INSERT INTO setting_value (sheet_id, setting_key, from_date, value_num)
    SELECT sheet_id, 'terms-' || grade, DATE '0001-01-01', terms_days FROM sheet_grade_terms;

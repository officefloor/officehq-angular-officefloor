-- Dated settings: each setting that carries a figure (floor, late-pct, terms, terms-<grade>,
-- clerk-limit, cap) keeps every value recorded, each from its from-date. The value in force on a date
-- is the one with the latest from-date on or before it; before every from-date a setting takes the
-- sheet's starting value (floor 1.00, late-pct 0.00, terms 14; none for the others). A NULL value is a
-- blank recorded from that date (no limit, no cap, or a grade using the sheet's terms). The old single
-- values on sheet and grade_terms are carried over as in force from the earliest date and are no longer used.
CREATE TABLE sheet_setting (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    setting_key VARCHAR(20) NOT NULL,
    from_date DATE NOT NULL,
    setting_value VARCHAR(40),
    PRIMARY KEY (sheet_id, setting_key, from_date)
);
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'floor', DATE '0001-01-01', CAST(floor AS VARCHAR(40)) FROM sheet WHERE floor <> 1.00;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'terms', DATE '0001-01-01', CAST(terms AS VARCHAR(40)) FROM sheet WHERE terms <> 14;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'late-pct', DATE '0001-01-01', CAST(late_pct AS VARCHAR(40)) FROM sheet WHERE late_pct <> 0.00;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'clerk-limit', DATE '0001-01-01', CAST(clerk_limit AS VARCHAR(40)) FROM sheet WHERE clerk_limit IS NOT NULL;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'cap', DATE '0001-01-01', CAST(cap AS VARCHAR(40)) FROM sheet WHERE cap IS NOT NULL;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT sheet_id, 'terms-' || grade, DATE '0001-01-01', CAST(terms AS VARCHAR(40)) FROM grade_terms;

-- Settings that carry a figure are dated: each value is recorded from a from-date and stays in force
-- until the next later from-date of its key. The keys: floor, late-pct, terms, terms-<grade>,
-- clerk-limit, cap. Before every from-date of a key the sheet's starting value applies (1.00, 0.00,
-- 14 days; none for the others). A value saved before this change applies from the beginning of time.
CREATE TABLE sheet_setting_dated (
    sheet_id      VARCHAR(200) NOT NULL REFERENCES sheet (id),
    setting_key   VARCHAR(50)  NOT NULL,
    from_date     DATE         NOT NULL,
    setting_value VARCHAR(200),
    set_by        VARCHAR(200) NOT NULL,
    PRIMARY KEY (sheet_id, setting_key, from_date)
);
INSERT INTO sheet_setting_dated (sheet_id, setting_key, from_date, setting_value, set_by)
    SELECT sheet_id, setting_key, DATE '0001-01-01', setting_value, set_by FROM sheet_setting
    WHERE setting_key IN ('floor', 'late-pct', 'terms', 'terms-A', 'terms-B', 'terms-C', 'clerk-limit', 'cap');
DELETE FROM sheet_setting
    WHERE setting_key IN ('floor', 'late-pct', 'terms', 'terms-A', 'terms-B', 'terms-C', 'clerk-limit', 'cap');

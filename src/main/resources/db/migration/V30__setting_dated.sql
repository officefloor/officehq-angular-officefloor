-- Settings that carry a figure are dated: each value is recorded from a from-date, and the value in
-- force on a date is the one with the latest from-date on or before it (none: the starting value).
CREATE TABLE sheet_setting_dated (
    sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    setting_key VARCHAR(50)  NOT NULL,
    from_date   DATE         NOT NULL,
    setting_val VARCHAR(200),
    PRIMARY KEY (sheet_id, setting_key, from_date)
);
-- A value saved before settings were dated has been in force all along.
INSERT INTO sheet_setting_dated (sheet_id, setting_key, from_date, setting_val)
    SELECT sheet_id, setting_key, DATE '0001-01-01', setting_val FROM sheet_setting
    WHERE setting_key IN ('clerk-limit', 'floor', 'terms', 'late-pct', 'cap', 'terms-A', 'terms-B', 'terms-C');
DELETE FROM sheet_setting
    WHERE setting_key IN ('clerk-limit', 'floor', 'terms', 'late-pct', 'cap', 'terms-A', 'terms-B', 'terms-C');

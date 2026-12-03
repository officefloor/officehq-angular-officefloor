-- Dated settings: a setting that carries a figure (clerk-limit, floor, terms, terms-<grade>, late-pct,
-- cap) is recorded from a from-date; the value in force on a date is the one with the latest from-date
-- on or before it, and before every from-date the sheet's starting value. A null value is a blank one
-- (no clerk limit, no cap). The policy date and the period numbering date stay undated in sheet_setting.
CREATE TABLE sheet_setting_dated (
    sheet_id      VARCHAR(200) NOT NULL,
    setting_key   VARCHAR(100) NOT NULL,
    from_date     DATE         NOT NULL,
    setting_value VARCHAR(200),
    PRIMARY KEY (sheet_id, setting_key, from_date)
);
-- A value recorded before settings were dated was in force from the start.
INSERT INTO sheet_setting_dated (sheet_id, setting_key, from_date, setting_value)
    SELECT sheet_id, setting_key, DATE '0001-01-01', setting_value FROM sheet_setting
    WHERE setting_key IN ('clerk-limit', 'floor', 'terms', 'terms-A', 'terms-B', 'terms-C', 'late-pct', 'cap');
DELETE FROM sheet_setting
    WHERE setting_key IN ('clerk-limit', 'floor', 'terms', 'terms-A', 'terms-B', 'terms-C', 'late-pct', 'cap');

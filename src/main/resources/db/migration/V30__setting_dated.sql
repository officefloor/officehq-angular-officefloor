-- A dated setting's values (the floor, the late percent, the terms and each grade's, the clerk limit, the cap),
-- each from a from-date: the value in force on a date is the one with the latest from-date on or before it.
-- A blank value (clerk limit, cap: none; a grade's terms: the sheet's terms) is stored as ''.
CREATE TABLE sheet_setting_dated (
  sheet_id      VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  setting_key   VARCHAR(100) NOT NULL,
  from_date     DATE         NOT NULL,
  setting_value VARCHAR(1000) NOT NULL,
  PRIMARY KEY (sheet_id, setting_key, from_date)
);
-- A value saved before settings were dated applied always: keep it from the earliest date.
INSERT INTO sheet_setting_dated (sheet_id, setting_key, from_date, setting_value)
  SELECT sheet_id, setting_key, DATE '0001-01-01', setting_value FROM sheet_setting
  WHERE setting_key IN ('floor', 'late-pct', 'terms', 'terms-A', 'terms-B', 'terms-C', 'clerk-limit', 'cap');
DELETE FROM sheet_setting
  WHERE setting_key IN ('floor', 'late-pct', 'terms', 'terms-A', 'terms-B', 'terms-C', 'clerk-limit', 'cap');

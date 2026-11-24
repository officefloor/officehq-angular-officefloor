-- Settings that carry a figure are dated: each saved value is in force from its from-date until the
-- next later from-date of the same key. Keys: floor (cents), late-pct (hundredths of a percent),
-- terms (days), terms-<grade> (days), clerk-limit (cents), cap (cents). A NULL value records "none"
-- from that date (no clerk limit, no cap, a grade using the sheet's terms). Before a key's first
-- from-date the sheet's starting value serves (floor 1.00, late-pct 0.00, terms 14; none otherwise).
CREATE TABLE setting_value (
  sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id),
  setting_key VARCHAR(40)  NOT NULL,
  from_date   DATE         NOT NULL,
  amount      BIGINT       NULL CHECK (amount IS NULL OR amount >= 0),
  PRIMARY KEY (sheet_id, setting_key, from_date)
);

-- Values already set stay in force for every date.
INSERT INTO setting_value (sheet_id, setting_key, from_date, amount)
  SELECT id, 'floor', DATE '0001-01-01', floor_cents FROM sheet WHERE floor_cents <> 100;
INSERT INTO setting_value (sheet_id, setting_key, from_date, amount)
  SELECT id, 'late-pct', DATE '0001-01-01', late_bp FROM sheet WHERE late_bp <> 0;
INSERT INTO setting_value (sheet_id, setting_key, from_date, amount)
  SELECT id, 'terms', DATE '0001-01-01', terms_days FROM sheet WHERE terms_days <> 14;
INSERT INTO setting_value (sheet_id, setting_key, from_date, amount)
  SELECT id, 'clerk-limit', DATE '0001-01-01', clerk_limit_cents FROM sheet WHERE clerk_limit_cents IS NOT NULL;
INSERT INTO setting_value (sheet_id, setting_key, from_date, amount)
  SELECT id, 'cap', DATE '0001-01-01', cap_cents FROM sheet WHERE cap_cents IS NOT NULL;
INSERT INTO setting_value (sheet_id, setting_key, from_date, amount)
  SELECT sheet_id, 'terms-' || grade, DATE '0001-01-01', terms_days FROM grade_terms;

ALTER TABLE sheet DROP COLUMN floor_cents;
ALTER TABLE sheet DROP COLUMN late_bp;
ALTER TABLE sheet DROP COLUMN terms_days;
ALTER TABLE sheet DROP COLUMN clerk_limit_cents;
ALTER TABLE sheet DROP COLUMN cap_cents;
DROP TABLE grade_terms;

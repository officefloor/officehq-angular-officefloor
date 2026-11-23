-- The policy settings (rounding, floor, cap, terms, late percent, clerk limit) are versioned together: every change
-- to one of them is a new version of the sheet's policy, numbered from 1 in the order made. A version's from-date is
-- the date the change applies from (null: no from-date, it counts on every date).
CREATE TABLE policy_version (
  sheet_id      VARCHAR(200)  NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  version_no    INT           NOT NULL,
  setting_key   VARCHAR(100)  NOT NULL,
  from_date     DATE,
  setting_value VARCHAR(1000) NOT NULL,
  PRIMARY KEY (sheet_id, version_no)
);
-- The values recorded before versions were kept are each a version, in from-date order; a value kept from the
-- earliest date (saved before settings were dated) has no from-date.
INSERT INTO policy_version (sheet_id, version_no, setting_key, from_date, setting_value)
  SELECT sheet_id,
         ROW_NUMBER() OVER (PARTITION BY sheet_id ORDER BY from_date, setting_key),
         setting_key,
         CASE WHEN from_date = DATE '0001-01-01' THEN NULL ELSE from_date END,
         setting_value
  FROM sheet_setting_dated
  WHERE setting_key IN ('rounding', 'floor', 'cap', 'terms', 'late-pct', 'clerk-limit');

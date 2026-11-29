-- The policy settings (rounding, floor, cap, terms, late-pct, clerk-limit) are versioned together:
-- every change to one of them is a new policy version, numbered from 1 per sheet in the order made.
-- A version records the key changed, its value and its from-date (null: in force always).
CREATE TABLE policy_version (
    sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    version_no  INT          NOT NULL,
    setting_key VARCHAR(50)  NOT NULL,
    from_date   DATE,
    setting_val VARCHAR(200),
    PRIMARY KEY (sheet_id, version_no)
);
-- Each policy value already recorded is a version, earliest from-date first; one in force all along
-- (recorded before settings were dated) has no from-date.
INSERT INTO policy_version (sheet_id, version_no, setting_key, from_date, setting_val)
    SELECT sheet_id,
           ROW_NUMBER() OVER (PARTITION BY sheet_id ORDER BY from_date, setting_key),
           setting_key,
           CASE WHEN from_date = DATE '0001-01-01' THEN NULL ELSE from_date END,
           setting_val
    FROM sheet_setting_dated
    WHERE setting_key IN ('rounding', 'floor', 'cap', 'terms', 'late-pct', 'clerk-limit');

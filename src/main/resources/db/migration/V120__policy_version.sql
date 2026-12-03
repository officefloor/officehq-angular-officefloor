-- Policy versions: the policy settings (rounding, floor, cap, terms, late-pct, clerk-limit) are versioned
-- together. Every change to one of them is a new version, numbered from 1 per sheet in the order made, with
-- the setting changed, its value and its from-date (NULL: no from-date, the version counts on every date).
-- A claim is under the number of versions whose from-date is on or before its date.
CREATE TABLE policy_version (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    version_no INT NOT NULL,
    setting_key VARCHAR(20) NOT NULL,
    setting_value VARCHAR(40),
    from_date DATE,
    PRIMARY KEY (sheet_id, version_no)
);

-- the values already recorded become the sheet's first versions, oldest from-date first
INSERT INTO policy_version (sheet_id, version_no, setting_key, setting_value, from_date)
SELECT sheet_id, ROW_NUMBER() OVER (PARTITION BY sheet_id ORDER BY from_date, setting_key), setting_key,
       setting_value, from_date
FROM sheet_setting
WHERE setting_key IN ('rounding', 'floor', 'cap', 'terms', 'late-pct', 'clerk-limit');

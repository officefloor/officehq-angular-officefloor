-- The policy settings (rounding, floor, cap, terms, late-pct, clerk-limit) are versioned together: every change to
-- one of them is a new version, numbered from 1 per sheet in the order made, in force from its from-date (null =
-- always). Kept per sheet, so mirrored in the ASOF snapshot schema (see V48).
CREATE TABLE policy_version (
    sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id),
    version     INT          NOT NULL,
    setting_key VARCHAR(100) NOT NULL,
    from_date   DATE,
    PRIMARY KEY (sheet_id, version)
);
CREATE TABLE ASOF.policy_version (
    sheet_id    VARCHAR(400),
    version     INT,
    setting_key VARCHAR(100),
    from_date   DATE
);
CREATE INDEX "ASOF_POLICY_VERSION_SHEET" ON ASOF.policy_version (sheet_id);
-- the changes already recorded become the first versions, in from-date order
INSERT INTO policy_version (sheet_id, version, setting_key, from_date)
SELECT sheet_id, ROW_NUMBER() OVER (PARTITION BY sheet_id ORDER BY from_date, setting_key), setting_key, from_date
FROM sheet_setting
WHERE setting_key IN ('rounding', 'floor', 'cap', 'terms', 'late-pct', 'clerk-limit');

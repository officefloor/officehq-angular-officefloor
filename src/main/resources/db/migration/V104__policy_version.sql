-- The policy settings (rounding, floor, cap, terms, late percent and clerk limit) are versioned together:
-- every change to one of them is a new policy version, numbered from 1 per sheet in the order made. Each
-- version keeps the key it changed, its from-date (null: none, it counts always) and the sheet's today when made.
CREATE TABLE policy_version (
    sheet_id     VARCHAR(200)  NOT NULL,
    version      INT           NOT NULL,
    setting_key  VARCHAR(100)  NOT NULL,
    from_date    DATE,
    made_on      DATE,
    PRIMARY KEY (sheet_id, version)
);
INSERT INTO policy_version (sheet_id, version, setting_key, from_date, made_on)
    SELECT sheet_id, ROW_NUMBER() OVER (PARTITION BY sheet_id ORDER BY id), setting_key, from_date, made_on
    FROM sheet_setting_dated_history
    WHERE setting_key IN ('rounding', 'floor', 'cap', 'terms', 'late-pct', 'clerk-limit');

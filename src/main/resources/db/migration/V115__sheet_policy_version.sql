-- The policy settings (rounding, floor, cap, terms, late-pct, clerk-limit) are versioned together:
-- each change to one of them is a new version, numbered from 1 (seq + 1) in the order made, in force
-- from that change's from-date (null: always). Each value already recorded for them carries over as
-- one version, earliest from-date first (those with none first).
CREATE TABLE sheet_policy_version (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    seq INT NOT NULL,
    from_date DATE,
    PRIMARY KEY (sheet_id, seq)
);
INSERT INTO sheet_policy_version (sheet_id, seq, from_date)
    SELECT sheet_id,
           ROW_NUMBER() OVER (PARTITION BY sheet_id ORDER BY from_date NULLS FIRST, setting_key) - 1,
           from_date
    FROM sheet_setting
    WHERE setting_key IN ('rounding', 'floor', 'cap', 'terms', 'late-pct', 'clerk-limit');

-- The policy settings (rounding, floor, cap, terms, late-pct, clerk-limit) are versioned together: every change
-- to one of them is a new policy version, numbered from 1 in the order made (by id within the sheet). A version
-- is in force for a claim when its from-date is on or before the claim's date; one with no from-date always is.
CREATE TABLE policy_version (
    id          BIGINT       AUTO_INCREMENT PRIMARY KEY,
    sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id),
    setting_key VARCHAR(40)  NOT NULL,
    from_date   DATE
);
CREATE INDEX policy_version_sheet ON policy_version (sheet_id, id);

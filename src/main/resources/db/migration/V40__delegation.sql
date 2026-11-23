-- A steward delegating the steward role to a user for a from-date to a to-date, inclusive, by the
-- sheet's today. While the sheet's today is inside the range the user acts as a steward.
CREATE TABLE delegation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    delegator VARCHAR(200) NOT NULL,
    user_name VARCHAR(200) NOT NULL,
    from_date DATE NOT NULL,
    to_date DATE NOT NULL
);
CREATE INDEX delegation_sheet_user ON delegation(sheet_id, user_name);

-- Each sheet's role per user name: clerk or steward. A name with no row is a clerk.
CREATE TABLE sheet_role (
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    user_name VARCHAR(200) NOT NULL,
    role      VARCHAR(20)  NOT NULL CHECK (role IN ('clerk', 'steward')),
    PRIMARY KEY (sheet_id, user_name)
);
-- Each sheet's settings by key, e.g. clerk-limit (two decimals; no row or null: no limit).
CREATE TABLE sheet_setting (
    sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    setting_key VARCHAR(50)  NOT NULL,
    setting_val VARCHAR(200),
    PRIMARY KEY (sheet_id, setting_key)
);

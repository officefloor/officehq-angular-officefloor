-- The role a user name has on a sheet: clerk or steward. A name with no row is a clerk.
CREATE TABLE sheet_role (
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    user_name VARCHAR(200) NOT NULL,
    role_name VARCHAR(20)  NOT NULL CHECK (role_name IN ('clerk', 'steward')),
    set_by    VARCHAR(200) NOT NULL,
    PRIMARY KEY (sheet_id, user_name)
);
-- A sheet's settings by key (clerk-limit: two decimals; null means no limit). No row means unset.
CREATE TABLE sheet_setting (
    sheet_id      VARCHAR(200) NOT NULL REFERENCES sheet (id),
    setting_key   VARCHAR(50)  NOT NULL,
    setting_value VARCHAR(200),
    set_by        VARCHAR(200) NOT NULL,
    PRIMARY KEY (sheet_id, setting_key)
);

-- A sheet's roles: a user name's role on the sheet (clerk or steward). A name with no row is a clerk.
CREATE TABLE sheet_role (
    sheet_id  VARCHAR(200) NOT NULL,
    user_name VARCHAR(200) NOT NULL,
    role      VARCHAR(20)  NOT NULL,
    PRIMARY KEY (sheet_id, user_name)
);
-- A sheet's settings by key. clerk-limit: a decimal with two places, null meaning no limit.
CREATE TABLE sheet_setting (
    sheet_id      VARCHAR(200) NOT NULL,
    setting_key   VARCHAR(100) NOT NULL,
    setting_value VARCHAR(200),
    PRIMARY KEY (sheet_id, setting_key)
);

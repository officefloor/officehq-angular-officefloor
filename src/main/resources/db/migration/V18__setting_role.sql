-- A sheet's settings, by key (e.g. clerk-limit: a limit with two decimals). A key with no row is blank.
CREATE TABLE sheet_setting (
  sheet_id      VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  setting_key   VARCHAR(100) NOT NULL,
  setting_value VARCHAR(1000) NOT NULL,
  PRIMARY KEY (sheet_id, setting_key)
);
-- The role assigned to a user name on a sheet. A name with no row is a clerk.
CREATE TABLE sheet_role (
  sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  user_name VARCHAR(200) NOT NULL,
  role      VARCHAR(20)  NOT NULL CHECK (role IN ('clerk', 'steward')),
  PRIMARY KEY (sheet_id, user_name)
);

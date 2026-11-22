-- A fourth role, restricted: acts as a clerk, but sees on the people list only their own person and the people of the
-- crews that person leads or belongs to.
CREATE TABLE sheet_role_r (
  sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  user_name VARCHAR(200) NOT NULL,
  role      VARCHAR(20)  NOT NULL CHECK (role IN ('clerk', 'steward', 'viewer', 'restricted')),
  PRIMARY KEY (sheet_id, user_name)
);
INSERT INTO sheet_role_r (sheet_id, user_name, role) SELECT sheet_id, user_name, role FROM sheet_role;
DROP TABLE sheet_role;
ALTER TABLE sheet_role_r RENAME TO sheet_role;

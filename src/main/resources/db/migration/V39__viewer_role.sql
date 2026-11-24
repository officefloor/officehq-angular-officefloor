-- A third role, viewer: sees everything on the sheet and can change nothing. The role check is
-- widened by rebuilding the table (its check constraint was unnamed).
CREATE TABLE sheet_role_v (
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  user_name  VARCHAR(200) NOT NULL,
  role       VARCHAR(20)  NOT NULL CONSTRAINT sheet_role_check CHECK (role IN ('clerk', 'steward', 'viewer')),
  set_by     VARCHAR(200) NOT NULL,
  set_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (sheet_id, user_name)
);
INSERT INTO sheet_role_v (sheet_id, user_name, role, set_by, set_at)
  SELECT sheet_id, user_name, role, set_by, set_at FROM sheet_role;
DROP TABLE sheet_role;
ALTER TABLE sheet_role_v RENAME TO sheet_role;

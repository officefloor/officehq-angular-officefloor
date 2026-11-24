-- A sheet's roles: a user name's role on the sheet (clerk or steward). A name with no row is a clerk.
CREATE TABLE sheet_role (
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  user_name  VARCHAR(200) NOT NULL,
  role       VARCHAR(20)  NOT NULL CHECK (role IN ('clerk', 'steward')),
  set_by     VARCHAR(200) NOT NULL,
  set_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (sheet_id, user_name)
);

-- A sheet's clerk limit in cents: a clerk may settle a claim only when its due is at or below it.
-- NULL means no limit.
ALTER TABLE sheet ADD COLUMN clerk_limit_cents BIGINT NULL CHECK (clerk_limit_cents IS NULL OR clerk_limit_cents >= 0);

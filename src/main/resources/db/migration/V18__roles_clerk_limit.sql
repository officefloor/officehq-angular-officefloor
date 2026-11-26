-- A sheet's roles: a user name is a clerk unless a role is set for it here (clerk or steward).
CREATE TABLE sheet_role (
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    user_name VARCHAR(200) NOT NULL,
    role      VARCHAR(20)  NOT NULL,
    PRIMARY KEY (sheet_id, user_name)
);
-- The sheet's clerk limit: a clerk may settle a claim only when its due is at or below it. NULL = no limit.
ALTER TABLE sheet ADD COLUMN clerk_limit DECIMAL(14, 2);

-- A sheet assigns a role to a user name: CLERK (the default for any name without a row) or STEWARD.
-- user_key (the name in lower case) keeps one role per name, ignoring case.
CREATE TABLE sheet_role (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    user_name VARCHAR(200) NOT NULL,
    user_key VARCHAR(200) GENERATED ALWAYS AS (LOWER(user_name)),
    role VARCHAR(20) NOT NULL CHECK (role IN ('clerk', 'steward')),
    CONSTRAINT sheet_role_user UNIQUE (sheet_id, user_key)
);
-- The sheet's clerk limit: a clerk may settle a claim only when its due is at or below it; NULL means no limit.
ALTER TABLE sheet ADD COLUMN clerk_limit DECIMAL(19, 2);

-- Each sheet assigns a role to a user name: clerk (the default for any name with no row) or steward.
CREATE TABLE sheet_role (
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    user_name VARCHAR(200) NOT NULL,
    role      VARCHAR(20)  NOT NULL CHECK (role IN ('clerk', 'steward')),
    PRIMARY KEY (sheet_id, user_name)
);
-- The sheet's clerk limit, in cents: a clerk can settle a claim only when its due is at or below it.
-- NULL: no limit.
ALTER TABLE sheet ADD COLUMN clerk_limit_cents BIGINT CHECK (clerk_limit_cents >= 0);

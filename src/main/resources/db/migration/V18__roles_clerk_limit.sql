-- Roles: a sheet's settings assign a role to a user name, clerk or steward. A name with no row is a
-- clerk. A clerk may settle a claim only when its due is at or below the sheet's clerk limit
-- (two decimals; NULL means no limit); a steward may settle any claim.
CREATE TABLE sheet_role (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    user_name VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    PRIMARY KEY (sheet_id, user_name)
);
ALTER TABLE sheet ADD COLUMN clerk_limit DECIMAL(15, 2);

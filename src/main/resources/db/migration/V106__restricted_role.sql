-- A fourth role, restricted: acts as a clerk, but sees on the people list only the people of the crews they lead or
-- belong to (by a person with the user's name) and that person themselves. Every other figure is over everyone.
-- The role check is rebuilt to allow it (the table is recreated, keeping every role assigned).
CREATE TABLE sheet_role_new (
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    user_name VARCHAR(200) NOT NULL,
    role      VARCHAR(20)  NOT NULL CHECK (role IN ('clerk', 'steward', 'viewer', 'restricted')),
    PRIMARY KEY (sheet_id, user_name)
);
INSERT INTO sheet_role_new (sheet_id, user_name, role) SELECT sheet_id, user_name, role FROM sheet_role;
DROP TABLE sheet_role;
ALTER TABLE sheet_role_new RENAME TO sheet_role;

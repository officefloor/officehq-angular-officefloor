-- A fourth role, restricted: sees on the people list only the people of the crews they lead or belong to
-- (by a person with the user's name) and that person themselves. The role check is rebuilt to allow it.
CREATE TABLE sheet_role_new (
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    user_name VARCHAR(200) NOT NULL,
    role      VARCHAR(20)  NOT NULL,
    PRIMARY KEY (sheet_id, user_name),
    CONSTRAINT sheet_role_known_4 CHECK (role IN ('clerk', 'steward', 'viewer', 'restricted'))
);
INSERT INTO sheet_role_new (sheet_id, user_name, role) SELECT sheet_id, user_name, role FROM sheet_role;
DROP TABLE sheet_role;
ALTER TABLE sheet_role_new RENAME TO sheet_role;

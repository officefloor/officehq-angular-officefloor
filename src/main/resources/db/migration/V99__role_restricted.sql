-- A fourth role, restricted: sees on the people list only the people of the crews they lead or
-- belong to (by a person with the user's name) and that person themselves. The role check is
-- unnamed, so the table is rebuilt with one that also admits restricted.
CREATE TABLE sheet_role_r (
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    user_name VARCHAR(200) NOT NULL,
    role_name VARCHAR(20)  NOT NULL CHECK (role_name IN ('clerk', 'steward', 'viewer', 'restricted')),
    set_by    VARCHAR(200) NOT NULL,
    PRIMARY KEY (sheet_id, user_name)
);
INSERT INTO sheet_role_r (sheet_id, user_name, role_name, set_by)
    SELECT sheet_id, user_name, role_name, set_by FROM sheet_role;
DROP TABLE sheet_role;
ALTER TABLE sheet_role_r RENAME TO sheet_role;

-- A third role, viewer: sees every screen and figure and can change nothing. The role check is
-- unnamed, so the table is rebuilt with one that also admits viewer.
CREATE TABLE sheet_role_v (
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    user_name VARCHAR(200) NOT NULL,
    role_name VARCHAR(20)  NOT NULL CHECK (role_name IN ('clerk', 'steward', 'viewer')),
    set_by    VARCHAR(200) NOT NULL,
    PRIMARY KEY (sheet_id, user_name)
);
INSERT INTO sheet_role_v (sheet_id, user_name, role_name, set_by)
    SELECT sheet_id, user_name, role_name, set_by FROM sheet_role;
DROP TABLE sheet_role;
ALTER TABLE sheet_role_v RENAME TO sheet_role;

-- A third role, VIEWER: sees the sheet and may change nothing. Replace the role column's check to allow it.
ALTER TABLE sheet_role ADD COLUMN role_name VARCHAR(20);
UPDATE sheet_role SET role_name = role;
ALTER TABLE sheet_role DROP COLUMN role;
ALTER TABLE sheet_role ALTER COLUMN role_name RENAME TO role;
ALTER TABLE sheet_role ALTER COLUMN role SET NOT NULL;
ALTER TABLE sheet_role ADD CONSTRAINT sheet_role_role CHECK (role IN ('clerk', 'steward', 'viewer'));

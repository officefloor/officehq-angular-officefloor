-- A fourth role, restricted: sees on the people list only the people of the crews they lead or
-- belong to and their own person; every other figure is still over everyone on the sheet.
ALTER TABLE sheet_role DROP CONSTRAINT sheet_role_check;
ALTER TABLE sheet_role ADD CONSTRAINT sheet_role_check CHECK (role IN ('clerk', 'steward', 'viewer', 'restricted'));

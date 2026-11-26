-- A fourth role, RESTRICTED: sees on the people list only the people of the crews they lead or belong to (by a
-- person with the user's name) and that person. Replace the role column's check to allow it.
ALTER TABLE sheet_role DROP CONSTRAINT sheet_role_role;
ALTER TABLE sheet_role ADD CONSTRAINT sheet_role_role CHECK (role IN ('clerk', 'steward', 'viewer', 'restricted'));

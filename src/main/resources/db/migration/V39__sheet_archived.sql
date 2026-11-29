-- A sheet can be archived by a steward: everything on it stays visible and every change to it is
-- refused from then on. A sheet starts not archived.
ALTER TABLE sheet ADD COLUMN archived BOOLEAN DEFAULT FALSE NOT NULL;

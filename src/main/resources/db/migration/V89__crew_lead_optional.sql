-- A crew whose lead leaves the sheet (transferred away) stays, with no lead (lead_id NULL) and its members.
ALTER TABLE crew ALTER COLUMN lead_id SET NULL;
ALTER TABLE ASOF.crew ALTER COLUMN lead_id SET NULL;

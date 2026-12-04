-- A crew whose lead has left the sheet (transferred away) stays, without a lead.
ALTER TABLE crew ALTER COLUMN lead_id SET NULL;

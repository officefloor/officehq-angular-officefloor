-- A crew outlives its lead: when the lead leaves the sheet (a transfer), the crew stays, lead-less.
ALTER TABLE crew ALTER COLUMN lead_id SET NULL;

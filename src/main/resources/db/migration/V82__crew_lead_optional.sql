-- A crew whose lead leaves the sheet (a transfer) stays, without a lead.
ALTER TABLE crew ALTER COLUMN lead_id SET NULL;

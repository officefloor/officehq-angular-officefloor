-- A crew keeps going without a lead when its lead is transferred to another sheet: the lead is then empty
-- (a crew still goes with its lead when that person is removed from the store).
ALTER TABLE crew ALTER COLUMN lead_id SET NULL;

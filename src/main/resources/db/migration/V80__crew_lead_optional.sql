-- A crew may be left without a lead: when its lead is transferred to another sheet the crew keeps its members.
ALTER TABLE crew ALTER COLUMN lead_person_id SET NULL;

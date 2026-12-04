-- The descendant sheet a plan names: its claims are generated for the person of the same name on that sheet,
-- by that sheet's rules. Null: the plan's own sheet and person.
ALTER TABLE plan ADD COLUMN target_sheet VARCHAR(200);

-- A plan may name one of its sheet's descendants: its claims are then made on that sheet, for the person of the same
-- name there. NULL: the plan's own sheet and person.
ALTER TABLE plan ADD COLUMN target_sheet_id VARCHAR(200) NULL;

-- A plan may name one of its sheet's descendants: its claims are then generated on that sheet, for the person there
-- of the plan person's name (none when there is no such person), by that sheet's rules and in that sheet's audit.
-- NULL: the plan's own sheet.
ALTER TABLE plan ADD COLUMN target_sheet_id VARCHAR(200);

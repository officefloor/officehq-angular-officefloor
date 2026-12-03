-- A plan may name one of its sheet's descendants: its claims are then generated on that sheet, for the person
-- there of the plan person's name (none when there is no such person), by that sheet's rules and in its audit.
-- NULL: the plan's claims are made on its own sheet.
ALTER TABLE plan ADD COLUMN target_sheet VARCHAR(200);

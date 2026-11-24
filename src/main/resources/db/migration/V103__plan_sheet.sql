-- A plan may name one of the sheet's descendants: its claims are then made on that sheet, for the
-- person of the same name there. NULL: the plan's own sheet.
ALTER TABLE sheet_plan ADD COLUMN target_sheet VARCHAR(200);

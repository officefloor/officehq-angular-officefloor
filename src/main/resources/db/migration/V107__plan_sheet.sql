-- A plan may name one of the sheet's descendants (target_sheet; NULL = the plan's own sheet). Its claims are then
-- generated for the person of the same name on that sheet, by that sheet's rules and written in that sheet's audit.
ALTER TABLE person_plan ADD COLUMN target_sheet VARCHAR(200);
ALTER TABLE ASOF.person_plan ADD COLUMN target_sheet VARCHAR(400);

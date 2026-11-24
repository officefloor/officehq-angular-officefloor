-- The plan a claim was generated from: the sheet the plan is on and its seq there (both null for a
-- claim not made by a plan). Changing a plan's amount changes the amount of its claims still DRAFT.
ALTER TABLE claim ADD COLUMN plan_sheet VARCHAR(255);
ALTER TABLE claim ADD COLUMN plan_seq INT;

-- The user a steward assigned a REVIEW claim to (null: never assigned); kept once the claim is reviewed.
ALTER TABLE claim ADD COLUMN review_assigned VARCHAR(200);

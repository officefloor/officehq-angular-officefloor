-- The user a steward assigned the REVIEW claim to (null: nobody). Kept once the claim leaves REVIEW.
ALTER TABLE claim ADD COLUMN review_assigned VARCHAR(255);

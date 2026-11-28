-- The user a steward assigned a REVIEW claim's review to (null: no one). Kept once the claim leaves REVIEW.
ALTER TABLE claim ADD COLUMN review_user VARCHAR(200);

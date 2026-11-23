-- The user a steward assigned a REVIEW claim to (trimmed), else null. Kept after the claim leaves REVIEW.
ALTER TABLE claim ADD COLUMN review_assignee VARCHAR(255);

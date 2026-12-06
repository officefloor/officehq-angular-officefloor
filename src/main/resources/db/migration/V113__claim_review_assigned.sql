-- The user a steward assigned a REVIEW claim to (null when none was assigned).
ALTER TABLE claim ADD COLUMN review_assigned VARCHAR(255);

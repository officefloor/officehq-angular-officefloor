-- A steward may assign a REVIEW claim to a user for review: the user it was last assigned to (null when never).
ALTER TABLE claim ADD COLUMN review_assigned VARCHAR(200);

-- The user a steward assigned a REVIEW claim to (trimmed); null when never assigned. The assignment
-- stays on the claim after its review ends.
ALTER TABLE claim ADD COLUMN review_user VARCHAR(200);

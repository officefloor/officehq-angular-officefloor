-- A steward can assign a REVIEW claim to a user: the user it was last assigned to (kept once it leaves REVIEW),
-- null when never assigned.
ALTER TABLE claim ADD COLUMN review_assigned VARCHAR(200);

-- A steward can assign a REVIEW claim to a user: the claim keeps the assigned user's name (null when never
-- assigned); the name stays when the claim's status moves on.
ALTER TABLE claim ADD COLUMN review_assignee VARCHAR(200);
ALTER TABLE ASOF.claim ADD COLUMN review_assignee VARCHAR(200);

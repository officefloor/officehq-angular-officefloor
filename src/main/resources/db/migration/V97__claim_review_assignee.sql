-- A steward may assign a REVIEW claim's review to a user: review_assignee names them (null: none).
ALTER TABLE claim ADD COLUMN review_assignee VARCHAR(200);

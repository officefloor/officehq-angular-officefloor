-- Who opened a claim (the signed-in user's name at the moment it was opened). Null for a claim never
-- opened. That user may not settle it (four eyes).
ALTER TABLE claim ADD COLUMN opened_by VARCHAR(200);

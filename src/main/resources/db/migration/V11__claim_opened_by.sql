-- The signed-in user who opened a claim (set when it moves to OPEN). NULL for a draft, or for a claim opened
-- before this column existed. The user who opened a claim cannot settle it (four eyes).
ALTER TABLE claim ADD COLUMN opened_by VARCHAR(200);

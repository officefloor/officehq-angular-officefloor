-- Who opened a claim (the signed-in user's name); null until it is opened. The one who opened a
-- claim cannot settle it (four eyes).
ALTER TABLE claim ADD COLUMN opened_by VARCHAR(100);

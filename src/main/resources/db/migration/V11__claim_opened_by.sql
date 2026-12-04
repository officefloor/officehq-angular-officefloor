-- The user who opened the claim (moved it to OPEN); NULL while it has never been opened.
-- That user may not settle it (four eyes).
ALTER TABLE claim ADD COLUMN opened_by VARCHAR(100);

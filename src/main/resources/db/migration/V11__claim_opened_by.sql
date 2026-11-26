-- Who opened a claim (the signed-in user's name); NULL for a claim never opened. That user may not settle it.
ALTER TABLE claim ADD COLUMN opened_by VARCHAR(200);

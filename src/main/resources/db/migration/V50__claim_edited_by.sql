-- The user who last edited the claim (through its form or its amount entry), else null.
ALTER TABLE claim ADD COLUMN edited_by VARCHAR(255);

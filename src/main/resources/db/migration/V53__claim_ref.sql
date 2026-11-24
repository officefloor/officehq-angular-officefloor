-- The claim's external reference (trimmed); NULL when it has none. Unique on the sheet without regard to case.
ALTER TABLE claim ADD COLUMN ref VARCHAR(255);

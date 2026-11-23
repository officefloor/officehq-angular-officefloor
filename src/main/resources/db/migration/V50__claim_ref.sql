-- A claim's external reference (trimmed); null when none. Unique on its sheet ignoring case (checked by the app).
ALTER TABLE claim ADD COLUMN ref VARCHAR(255);

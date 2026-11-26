-- A claim's external reference (trimmed; null for none), used at most once per sheet ignoring case.
ALTER TABLE claim ADD COLUMN ref VARCHAR(200);

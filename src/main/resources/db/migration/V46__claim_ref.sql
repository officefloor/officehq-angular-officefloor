-- A claim's external reference (null: none); unique on the sheet without regard to case.
ALTER TABLE claim ADD COLUMN ref VARCHAR(220);

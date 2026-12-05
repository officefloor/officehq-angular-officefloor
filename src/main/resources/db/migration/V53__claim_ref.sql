-- A claim's external reference (NULL = none); unique on its sheet, compared without regard to case.
ALTER TABLE claim ADD COLUMN ref VARCHAR(600);

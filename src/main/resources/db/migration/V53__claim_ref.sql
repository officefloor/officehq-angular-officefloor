-- A claim's external reference (NULL = none); unique on its sheet, comparing without regard to case.
ALTER TABLE claim ADD COLUMN ref VARCHAR(200);
ALTER TABLE ASOF.claim ADD COLUMN ref VARCHAR(200);

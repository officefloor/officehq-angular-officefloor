-- The claim's external reference (trimmed); null when it has none. Unique on the sheet, compared without regard to case.
ALTER TABLE claim ADD COLUMN ext_ref VARCHAR(250);
CREATE INDEX claim_ext_ref ON claim(sheet_id, ext_ref);

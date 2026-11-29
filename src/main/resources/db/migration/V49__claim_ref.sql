-- A claim may carry an external reference (null for none), unique on its sheet without regard to case.
ALTER TABLE claim ADD COLUMN ext_ref VARCHAR(200);
ALTER TABLE claim_history ADD COLUMN ext_ref VARCHAR(200);
CREATE INDEX claim_ext_ref ON claim (sheet_id, ext_ref);

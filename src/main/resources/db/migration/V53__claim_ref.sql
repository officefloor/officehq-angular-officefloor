-- A claim's external reference: stored trimmed, null when none was given. A reference is unique on its
-- sheet, compared without regard to case; ref_key is the comparison form (null for no reference).
ALTER TABLE claim ADD COLUMN ref VARCHAR(500);
ALTER TABLE claim ADD COLUMN ref_key VARCHAR(500) GENERATED ALWAYS AS (LOWER(ref));
ALTER TABLE claim ADD CONSTRAINT claim_sheet_ref_unique UNIQUE (sheet_id, ref_key);

-- A DRAFT claim's lines, oldest first, one per line: "<qty>|<unit>|<label>"; '' when none.
ALTER TABLE claim ADD COLUMN claim_lines VARCHAR(1000000) DEFAULT '' NOT NULL;

-- A claim's due-by, fixed when the claim is created: its date plus the terms of its person's grade in
-- force on its date (terms-<grade>, else the sheet's terms, else 14). It does not move when the terms or
-- the claim's date change later. Existing claims take their date plus the sheet's terms now.
ALTER TABLE claim ADD COLUMN due_by DATE;
UPDATE claim c SET due_by = DATEADD(DAY, COALESCE((SELECT CAST(s.setting_val AS INT) FROM sheet_setting s
    WHERE s.sheet_id = c.sheet_id AND s.setting_key = 'terms' AND s.setting_val <> ''), 14), c.claim_date);

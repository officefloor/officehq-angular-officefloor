-- A claim's due-by date, fixed when the claim is created from the terms of its person's grade on the
-- claim's date (a grade's own terms, else the sheet's). Existing claims take their date plus the
-- sheet's terms (14 days until set), as they showed before.
ALTER TABLE claim ADD COLUMN due_by DATE;
UPDATE claim c SET due_by = DATEADD(DAY, COALESCE((SELECT CAST(s.setting_value AS INT) FROM sheet_setting s
    WHERE s.sheet_id = c.sheet_id AND s.setting_key = 'terms' AND s.setting_value <> ''), 14), c.claim_date);
ALTER TABLE claim ALTER COLUMN due_by SET NOT NULL;

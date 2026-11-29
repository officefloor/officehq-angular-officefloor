-- A claim's due-by is fixed when the claim is created: its date plus the terms of its person's grade
-- in force on that date (the sheet setting terms-<grade>), or the sheet's terms when the grade has
-- none (14 until set). It does not move when the terms or the claim's date change later. Claims
-- already stored take their date plus the sheet's terms as they stand.
ALTER TABLE claim ADD COLUMN due_by DATE;
UPDATE claim c SET due_by = DATEADD(DAY, COALESCE((SELECT CAST(NULLIF(s.setting_value, '') AS INT)
    FROM sheet_setting s WHERE s.sheet_id = c.sheet_id AND s.setting_key = 'terms'), 14), c.claim_date);
ALTER TABLE claim ALTER COLUMN due_by SET NOT NULL;

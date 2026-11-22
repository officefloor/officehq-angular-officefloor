-- A claim's due-by is fixed when the claim is created: its date plus the terms of its person's grade
-- in force on that date (a grade's own terms, setting terms-<grade>, else the sheet's terms). It does
-- not change when the terms or the claim's date change later. Existing claims take the sheet's terms now.
ALTER TABLE claim ADD COLUMN due_by DATE;
UPDATE claim SET due_by = DATEADD(DAY, COALESCE((SELECT CAST(s.setting_value AS INT) FROM sheet_setting s
  WHERE s.sheet_id = claim.sheet_id AND s.setting_key = 'terms'), 14), claim_date);
ALTER TABLE claim ALTER COLUMN due_by SET NOT NULL;

-- Each policy version keeps the setting it changed and the value set (null: cleared), so the versions
-- can be listed. Versions carried over from the settings already recorded (see V115) take theirs from
-- that setting, matched in the same order V115 numbered them.
ALTER TABLE sheet_policy_version ADD COLUMN setting_key VARCHAR(100);
ALTER TABLE sheet_policy_version ADD COLUMN setting_value VARCHAR(200);
UPDATE sheet_policy_version v SET
    setting_key = (SELECT s.setting_key FROM (
        SELECT sheet_id, setting_key,
               ROW_NUMBER() OVER (PARTITION BY sheet_id ORDER BY from_date NULLS FIRST, setting_key) - 1 AS seq
        FROM sheet_setting
        WHERE setting_key IN ('rounding', 'floor', 'cap', 'terms', 'late-pct', 'clerk-limit')) s
        WHERE s.sheet_id = v.sheet_id AND s.seq = v.seq),
    setting_value = (SELECT s.setting_value FROM (
        SELECT sheet_id, setting_value,
               ROW_NUMBER() OVER (PARTITION BY sheet_id ORDER BY from_date NULLS FIRST, setting_key) - 1 AS seq
        FROM sheet_setting
        WHERE setting_key IN ('rounding', 'floor', 'cap', 'terms', 'late-pct', 'clerk-limit')) s
        WHERE s.sheet_id = v.sheet_id AND s.seq = v.seq);

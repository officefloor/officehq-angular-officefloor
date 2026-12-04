-- Each policy version keeps the value it set for its key (null: blank), so the versions can be listed as
-- <version> <from-date> <key>=<value>. Versions made before this keep the value recorded with them in the
-- dated history, matched by the order made (as V104 numbered them).
ALTER TABLE policy_version ADD COLUMN setting_value VARCHAR(200);
UPDATE policy_version p SET setting_value = (
    SELECT h.setting_value FROM (
        SELECT sheet_id, setting_value, ROW_NUMBER() OVER (PARTITION BY sheet_id ORDER BY id) AS rn
        FROM sheet_setting_dated_history
        WHERE setting_key IN ('rounding', 'floor', 'cap', 'terms', 'late-pct', 'clerk-limit')) h
    WHERE h.sheet_id = p.sheet_id AND h.rn = p.version);

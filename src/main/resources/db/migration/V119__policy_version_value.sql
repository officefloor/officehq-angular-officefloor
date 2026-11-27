-- Each policy version keeps the value its change set (NULL = cleared), so the versions can be listed as
-- <version> <from> <key>=<value>. Kept per sheet, so mirrored in the ASOF snapshot schema (see V48).
ALTER TABLE policy_version ADD COLUMN setting_value VARCHAR(200);
ALTER TABLE ASOF.policy_version ADD COLUMN setting_value VARCHAR(200);
-- versions already made take the value their setting holds for their from-date
UPDATE policy_version pv SET setting_value = (SELECT s.setting_value FROM sheet_setting s
    WHERE s.sheet_id = pv.sheet_id AND s.setting_key = pv.setting_key AND s.from_date = pv.from_date);

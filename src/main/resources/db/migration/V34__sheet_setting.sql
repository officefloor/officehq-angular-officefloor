-- Settings that carry a figure are dated: each value saved is recorded from a from-date (null: from
-- the beginning of time) and is in force until the key's next from-date. Keys: floor, late-pct,
-- terms, terms-A, terms-B, terms-C, clerk-limit, cap. A null value means none (no limit, no cap, a
-- grade using the sheet's terms). The sheet's own columns for these keys are no longer read; their
-- values, where not the starting one, carry over as in force from the beginning of time.
CREATE TABLE sheet_setting (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    setting_key VARCHAR(40) NOT NULL,
    from_date DATE,
    setting_value VARCHAR(40)
);
CREATE INDEX sheet_setting_sheet ON sheet_setting(sheet_id);
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'floor', NULL, CAST(floor AS VARCHAR) FROM sheet WHERE floor <> 1.00;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'late-pct', NULL, CAST(late_pct AS VARCHAR) FROM sheet WHERE late_pct <> 0.00;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'terms', NULL, CAST(terms AS VARCHAR) FROM sheet WHERE terms <> 14;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'terms-A', NULL, CAST(terms_a AS VARCHAR) FROM sheet WHERE terms_a IS NOT NULL;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'terms-B', NULL, CAST(terms_b AS VARCHAR) FROM sheet WHERE terms_b IS NOT NULL;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'terms-C', NULL, CAST(terms_c AS VARCHAR) FROM sheet WHERE terms_c IS NOT NULL;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'clerk-limit', NULL, CAST(clerk_limit AS VARCHAR) FROM sheet WHERE clerk_limit IS NOT NULL;
INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value)
    SELECT id, 'cap', NULL, CAST(cap AS VARCHAR) FROM sheet WHERE cap IS NOT NULL;

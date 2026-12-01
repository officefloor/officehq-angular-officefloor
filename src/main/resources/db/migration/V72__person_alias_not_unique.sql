-- A transfer that merges the arriving person into one already on the sheet joins both people's
-- aliases, so one person may hold aliases that compare alike. The app still checks that an alias
-- added by hand is not already in use on the sheet.
ALTER TABLE person_alias DROP CONSTRAINT person_alias_sheet_unique;
CREATE INDEX person_alias_sheet_key ON person_alias (sheet_id, alias_key);

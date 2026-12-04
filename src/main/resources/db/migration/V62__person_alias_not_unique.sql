-- A transfer that merges the arriving person into one already on the sheet joins their aliases, so two
-- aliases of that person may be equal as names are compared. The app still refuses an alias added that
-- equals any name or alias on the sheet.
DROP INDEX person_alias_sheet_key;
CREATE INDEX person_alias_sheet_key ON person_alias (sheet_id, alias_key);

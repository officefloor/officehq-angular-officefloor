-- A transfer that merges the arriving person into one already on the sheet joins their aliases to
-- that person's as they are, so two aliases of one person may now differ only in case. Uniqueness
-- of a new name or alias against every name and alias on the sheet is kept by the app.
DROP INDEX person_alias_sheet_key;
CREATE INDEX person_alias_sheet_key ON person_alias (sheet_id, alias_key);

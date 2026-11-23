-- A transfer that merges the arriving person into one already on the sheet joins their aliases as
-- they are, so two aliases of one person may now share a key (e.g. "Addie" and "addie"). Adding an
-- alias is still checked by the app against every name and alias on the sheet.
DROP INDEX person_alias_sheet_key;
CREATE INDEX person_alias_sheet_key ON person_alias(sheet_id, alias_key);

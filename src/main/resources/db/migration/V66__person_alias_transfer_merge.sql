-- A transfer that merges the arriving person into one already on the sheet joins their aliases, so one
-- person may hold aliases that differ only in case (e.g. "Addie" and "addie"). Uniqueness of names and
-- aliases among different people is kept by the app; the store keeps each alias text once per sheet.
DROP INDEX person_alias_unique;
CREATE UNIQUE INDEX person_alias_unique ON person_alias (sheet_id, alias);
CREATE INDEX person_alias_key ON person_alias (sheet_id, alias_key);

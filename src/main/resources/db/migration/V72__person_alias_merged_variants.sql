-- A transfer that merges the arriving person into one already on the sheet joins their name and aliases to the
-- other's as they are, so one person may hold aliases that differ only in case (Addie and addie). Aliases stay
-- unique among themselves exactly as written; adding an alias still checks it against every name and alias on the
-- sheet ignoring case.
DROP INDEX person_alias_sheet_key;
CREATE UNIQUE INDEX person_alias_sheet_alias ON person_alias (sheet_id, alias);
CREATE INDEX person_alias_sheet_key ON person_alias (sheet_id, alias_key);

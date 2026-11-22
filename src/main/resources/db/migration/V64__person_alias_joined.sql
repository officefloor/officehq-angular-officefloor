-- A transfer that merges the arriving person into someone already on the sheet joins their aliases, so one person
-- may hold two aliases that compare equal (e.g. Addie and addie). An alias key is still never on two people of a
-- sheet (checked by the app); a person never holds the same alias twice.
DROP INDEX person_alias_sheet_key;
ALTER TABLE person_alias DROP PRIMARY KEY;
ALTER TABLE person_alias ADD PRIMARY KEY (person_id, alias);
CREATE INDEX person_alias_sheet_key ON person_alias(sheet_id, alias_key);

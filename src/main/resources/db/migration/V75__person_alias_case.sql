-- A person arriving by transfer may be merged into a person of the other sheet; their name and aliases join that
-- person's aliases even when one differs from an alias already there only by case (e.g. "addie" beside "Addie").
-- Aliases alike ignoring case are therefore no longer refused by the store: adding an alias still checks, under the
-- sheet's lock, that it equals no name or alias on the sheet. Only an exact repeat on the sheet is refused.
DROP INDEX person_alias_sheet_key;
CREATE INDEX person_alias_sheet_key ON person_alias (sheet_id, alias_key);
CREATE UNIQUE INDEX person_alias_sheet_alias ON person_alias (sheet_id, alias);

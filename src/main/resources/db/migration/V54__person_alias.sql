-- A person's aliases: stored trimmed, with alias_key the trimmed, lower-cased alias as names are compared.
-- An alias is unique on its sheet (and, checked by the app, never equal to a name on it).
CREATE TABLE person_alias (
  person_id BIGINT NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  alias_key VARCHAR(200) NOT NULL,
  sheet_id VARCHAR(200) NOT NULL,
  alias VARCHAR(200) NOT NULL,
  PRIMARY KEY (person_id, alias_key)
);
CREATE UNIQUE INDEX person_alias_sheet_key ON person_alias(sheet_id, alias_key);

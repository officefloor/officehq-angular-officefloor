-- A person's aliases: other names they go by, stored trimmed. An alias shares the names'
-- uniqueness on the sheet (compared lower-cased), against every name and every alias.
CREATE TABLE person_alias (
  id         BIGINT       AUTO_INCREMENT PRIMARY KEY,
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  person_id  BIGINT       NOT NULL REFERENCES person (id),
  alias      VARCHAR(200) NOT NULL,
  alias_key  VARCHAR(200) GENERATED ALWAYS AS (LOWER(alias)),
  created_by VARCHAR(200) NOT NULL,
  created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX person_alias_sheet_key ON person_alias (sheet_id, alias_key);
CREATE INDEX person_alias_person ON person_alias (person_id);

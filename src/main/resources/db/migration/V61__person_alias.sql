-- A person's aliases, stored trimmed; alias_key is the case-folded alias. Aliases share the names'
-- uniqueness on a sheet (checked against person.name_key when added), and are unique among themselves.
CREATE TABLE person_alias (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    person_id BIGINT NOT NULL REFERENCES person (id),
    sheet_id VARCHAR(200) NOT NULL,
    alias VARCHAR(500) NOT NULL,
    alias_key VARCHAR(500) GENERATED ALWAYS AS (LOWER(alias))
);
CREATE UNIQUE INDEX person_alias_sheet_key ON person_alias (sheet_id, alias_key);

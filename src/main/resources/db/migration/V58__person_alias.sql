-- A person's aliases: other names the person is found by. An alias is stored trimmed; alias_key holds
-- it trimmed and lower-cased (as names are compared). No alias repeats on a sheet, and none equals a
-- name on it (checked by the app).
CREATE TABLE person_alias (
    person_id BIGINT NOT NULL REFERENCES person(id),
    sheet_id VARCHAR(200) NOT NULL,
    alias VARCHAR(255) NOT NULL,
    alias_key VARCHAR(500) NOT NULL
);
CREATE UNIQUE INDEX person_alias_sheet_key ON person_alias(sheet_id, alias_key);

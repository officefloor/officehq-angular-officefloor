-- A person's aliases: other names they go by, stored trimmed. An alias shares the names' uniqueness on
-- the sheet (ignoring case): no alias equals any name or other alias there (checked by the server).
CREATE TABLE person_alias (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    person_id BIGINT       NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    alias     VARCHAR(200) NOT NULL
);
CREATE INDEX person_alias_sheet ON person_alias (sheet_id, id);

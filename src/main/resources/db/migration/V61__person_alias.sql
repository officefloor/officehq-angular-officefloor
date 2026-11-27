-- A person's aliases (stored without surrounding spaces). An alias shares the names' uniqueness on the sheet: it
-- equals, ignoring case, no person's name and no other alias on the sheet.
CREATE TABLE person_alias (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT       NOT NULL REFERENCES person (id),
    alias     VARCHAR(500) NOT NULL
);
CREATE INDEX person_alias_sheet ON person_alias (sheet_id);
CREATE TABLE ASOF.person_alias (
    id        BIGINT       NOT NULL,
    sheet_id  VARCHAR(400) NOT NULL,
    person_id BIGINT       NOT NULL,
    alias     VARCHAR(500) NOT NULL
);
CREATE INDEX "ASOF_PERSON_ALIAS_SHEET" ON ASOF.person_alias (sheet_id);

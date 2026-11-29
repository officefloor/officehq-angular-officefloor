-- A person on a sheet: a name (never blank) and a grade (A, B or C). People are listed in the
-- order they were added, which is the order of their ids.
CREATE TABLE person (
    id         BIGINT       AUTO_INCREMENT PRIMARY KEY,
    sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
    name       VARCHAR(200) NOT NULL,
    grade      CHAR(1)      NOT NULL CHECK (grade IN ('A', 'B', 'C')),
    created_by VARCHAR(200) NOT NULL,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX person_sheet ON person (sheet_id, id);

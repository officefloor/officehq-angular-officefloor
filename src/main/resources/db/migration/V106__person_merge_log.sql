-- Each merge made on a sheet (newest has the largest id), so the last merge into a person can be undone on
-- the sheet-today it was made by the steward who made it. Records what the merged person brought: the
-- claims that came from them, their own aliases (own) and the alias their name became (not own), the
-- statement count they had, and a copy of their rows (person and the rows removed with them), column by
-- column, to put them back.
CREATE TABLE person_merge (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    from_id     BIGINT       NOT NULL,
    into_id     BIGINT       NOT NULL,
    from_name   VARCHAR(200) NOT NULL,
    merged_on   DATE         NOT NULL,
    merged_by   VARCHAR(200) NOT NULL,
    statements  INT          NOT NULL DEFAULT 0,
    undone      BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX person_merge_into ON person_merge (sheet_id, into_id, id);

CREATE TABLE person_merge_claim (
    merge_id BIGINT NOT NULL REFERENCES person_merge (id) ON DELETE CASCADE,
    claim_id BIGINT NOT NULL
);

CREATE TABLE person_merge_alias (
    merge_id BIGINT  NOT NULL REFERENCES person_merge (id) ON DELETE CASCADE,
    alias_id BIGINT  NOT NULL,
    own      BOOLEAN NOT NULL
);

CREATE TABLE person_merge_row (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    merge_id    BIGINT         NOT NULL REFERENCES person_merge (id) ON DELETE CASCADE,
    table_name  VARCHAR(100)   NOT NULL,
    row_no      INT            NOT NULL,
    column_name VARCHAR(100)   NOT NULL,
    column_value VARCHAR(100000)
);
CREATE INDEX person_merge_row_merge ON person_merge_row (merge_id, table_name, row_no, id);

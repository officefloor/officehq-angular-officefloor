-- Each merge of one person into another on a sheet, kept so the steward who made it can undo it on the same
-- sheet-today: who made it, the sheet-today it was made on, the alias the merged name became, and whether undone.
CREATE TABLE person_merge (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id      VARCHAR(200) NOT NULL,
    from_id       BIGINT       NOT NULL,
    into_id       BIGINT       NOT NULL,
    by_user       VARCHAR(200) NOT NULL,
    made_on       DATE,
    name_alias_id BIGINT,
    undone        BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX person_merge_into ON person_merge (sheet_id, into_id, id);
-- The merged person's row as it was when they left the sheet (the stored columns of person, without name_key).
CREATE TABLE person_merge_person AS SELECT * FROM person WHERE FALSE;
ALTER TABLE person_merge_person DROP COLUMN name_key;
ALTER TABLE person_merge_person ADD COLUMN merge_id BIGINT;
-- The claims that came from the merged person, with the list order they had.
CREATE TABLE person_merge_claim (
    merge_id   BIGINT NOT NULL,
    claim_id   BIGINT NOT NULL,
    list_order BIGINT
);
-- The merged person's own aliases, which went to the other.
CREATE TABLE person_merge_alias (
    merge_id BIGINT NOT NULL,
    alias_id BIGINT NOT NULL
);
-- The merged person's dated grades and terms.
CREATE TABLE person_merge_grade (
    merge_id  BIGINT     NOT NULL,
    from_date DATE,
    grade     VARCHAR(3) NOT NULL
);
CREATE TABLE person_merge_terms (
    merge_id  BIGINT NOT NULL,
    from_date DATE   NOT NULL,
    days      INT
);

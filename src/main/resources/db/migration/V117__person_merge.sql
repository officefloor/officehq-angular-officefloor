-- A steward's merge of a person into another, kept so it can be undone (by the same steward, on the same
-- sheet-today it was made). undone marks a merge already undone. The merged person's own rows are kept beside it:
-- their person row, dated grades and terms (merge_*), the claims that came from them (with their list key then) and
-- the aliases that went to the other (own = one of their own aliases, not their name).
CREATE TABLE person_merge (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    from_id   BIGINT       NOT NULL,
    into_id   BIGINT       NOT NULL,
    merged_on DATE         NOT NULL,
    merged_by VARCHAR(200) NOT NULL,
    undone    BOOLEAN      DEFAULT FALSE NOT NULL
);
CREATE INDEX person_merge_into ON person_merge (sheet_id, into_id, id);
CREATE TABLE person_merge_claim (
    merge_id BIGINT NOT NULL REFERENCES person_merge (id),
    claim_id BIGINT NOT NULL,
    list_key BIGINT
);
CREATE TABLE person_merge_alias (
    merge_id BIGINT       NOT NULL REFERENCES person_merge (id),
    alias_id BIGINT       NOT NULL,
    alias    VARCHAR(500) NOT NULL,
    own      BOOLEAN      NOT NULL
);
CREATE TABLE merge_person AS SELECT * FROM person WITH NO DATA;
ALTER TABLE merge_person ADD COLUMN merge_id BIGINT;
CREATE TABLE merge_person_grade AS SELECT * FROM person_grade WITH NO DATA;
ALTER TABLE merge_person_grade ADD COLUMN merge_id BIGINT;
CREATE TABLE merge_person_terms AS SELECT * FROM person_terms WITH NO DATA;
ALTER TABLE merge_person_terms ADD COLUMN merge_id BIGINT;

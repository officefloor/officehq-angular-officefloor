-- What a merge needs kept so the steward who made it can undo it on the same sheet-today: the person
-- merged into, who merged, the order merges were made in (merge_seq: the last into a person is undone),
-- and what the merged person had that a person row needs again.
CREATE SEQUENCE person_merge_seq;
ALTER TABLE person_merged ADD COLUMN into_id BIGINT;
ALTER TABLE person_merged ADD COLUMN merged_by VARCHAR(200);
ALTER TABLE person_merged ADD COLUMN merge_seq BIGINT;
ALTER TABLE person_merged ADD COLUMN created_by VARCHAR(200);
ALTER TABLE person_merged ADD COLUMN origin VARCHAR(255);
ALTER TABLE person_merged ADD COLUMN transferred_on DATE;
ALTER TABLE person_merged ADD COLUMN transferred_by VARCHAR(255);
CREATE INDEX person_merged_into ON person_merged (sheet_id, into_id);
-- The claims and aliases a merge moved from the merged person to the other (kind CLAIM or ALIAS), and the
-- alias the merged person's name became (kind NAME).
CREATE TABLE person_merge_item (
    merged_id BIGINT      NOT NULL,
    kind      VARCHAR(10) NOT NULL,
    item_id   BIGINT      NOT NULL
);
CREATE INDEX person_merge_item_merged ON person_merge_item (merged_id);
-- The merged person's dated grades (and their history) and dated terms, kept as they stood when merged so an
-- undone merge gives them back (a claim's figure follows the grade in force on its date).
CREATE TABLE person_merged_grade (
    sheet_id  VARCHAR(200) NOT NULL,
    person_id BIGINT       NOT NULL,
    grade     VARCHAR(20)  NOT NULL,
    from_date DATE,
    set_by    VARCHAR(200) NOT NULL,
    set_at    TIMESTAMP    NOT NULL
);
CREATE INDEX person_merged_grade_person ON person_merged_grade (person_id);
CREATE TABLE person_merged_grade_log (
    id        BIGINT       NOT NULL,
    sheet_id  VARCHAR(200) NOT NULL,
    person_id BIGINT       NOT NULL,
    grade     VARCHAR(20)  NOT NULL,
    from_date DATE,
    made_on   DATE         NOT NULL
);
CREATE INDEX person_merged_grade_log_person ON person_merged_grade_log (person_id);
CREATE TABLE person_merged_terms (
    sheet_id  VARCHAR(200) NOT NULL,
    person_id BIGINT       NOT NULL,
    terms     INT,
    from_date DATE         NOT NULL,
    set_by    VARCHAR(200) NOT NULL,
    made_on   DATE
);
CREATE INDEX person_merged_terms_person ON person_merged_terms (person_id);

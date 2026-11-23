-- Each merge of a person into another on a sheet, so the last merge into a person can be undone by the steward who
-- made it on the sheet's today it was made. The merged person's row, grades and terms are kept as they were, with
-- the claims that moved and the aliases that were theirs; undoing marks the merge undone.
CREATE TABLE merge_log (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id         VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  into_id          BIGINT       NOT NULL,
  from_id          BIGINT       NOT NULL,
  from_name        VARCHAR(200) NOT NULL,
  by_user          VARCHAR(200) NOT NULL,
  merged_on        DATE         NOT NULL,
  name_alias_added BOOLEAN      DEFAULT FALSE NOT NULL,
  undone           BOOLEAN      DEFAULT FALSE NOT NULL
);
CREATE INDEX merge_log_into ON merge_log(sheet_id, into_id, id);
CREATE TABLE merge_log_claim (
  merge_id BIGINT NOT NULL REFERENCES merge_log(id) ON DELETE CASCADE,
  claim_id BIGINT NOT NULL
);
CREATE TABLE merge_log_alias (
  merge_id BIGINT       NOT NULL REFERENCES merge_log(id) ON DELETE CASCADE,
  alias    VARCHAR(200) NOT NULL
);
CREATE TABLE merge_log_grade (
  merge_id  BIGINT      NOT NULL REFERENCES merge_log(id) ON DELETE CASCADE,
  from_date DATE,
  grade     VARCHAR(20) NOT NULL
);
CREATE TABLE merge_log_terms (
  merge_id  BIGINT NOT NULL REFERENCES merge_log(id) ON DELETE CASCADE,
  from_date DATE   NOT NULL,
  terms     INT
);
-- The merged person's row as it was, column for column (the person table's own columns, without data).
CREATE TABLE merge_log_person AS SELECT * FROM person WITH NO DATA;
ALTER TABLE merge_log_person ADD COLUMN merge_id BIGINT;

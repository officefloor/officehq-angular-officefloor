-- Each merge of one person into another, kept so the steward who made it can undo the last merge
-- into a person on the same sheet-today: the merged person's own row (as it stood when merged),
-- their dated grades and terms, and which claims and aliases came from them, are kept here.
-- The person's id is kept too, so an undo brings them back as the same person.
CREATE TABLE person_merge (
  id           BIGINT       AUTO_INCREMENT PRIMARY KEY,
  sheet_id     VARCHAR(200) NOT NULL REFERENCES sheet (id),
  from_id      BIGINT       NOT NULL,
  into_id      BIGINT       NOT NULL,
  merged_by    VARCHAR(200) NOT NULL,
  merged_on    DATE         NOT NULL,
  undone       BOOLEAN      NOT NULL DEFAULT FALSE,
  name         VARCHAR(200) NOT NULL,
  grade        VARCHAR(1)   NOT NULL,
  version      BIGINT       NOT NULL,
  created_by   VARCHAR(200) NOT NULL,
  terms_days   INT,
  contact      VARCHAR(200),
  origin_sheet VARCHAR(255),
  tags         VARCHAR(1000),
  flag_reason  VARCHAR(500),
  flag_until   DATE,
  approver     VARCHAR(200),
  arrived_on   DATE,
  name_alias_id BIGINT
);
CREATE INDEX person_merge_into ON person_merge (sheet_id, into_id, id);

-- What came from the merged person: kind CLAIM (a claim id) or ALIAS (a person_alias id).
CREATE TABLE person_merge_item (
  merge_id BIGINT      NOT NULL REFERENCES person_merge (id),
  kind     VARCHAR(10) NOT NULL,
  item_id  BIGINT      NOT NULL
);
CREATE INDEX person_merge_item_merge ON person_merge_item (merge_id);

-- The merged person's dated grades and terms, as they stood when merged.
CREATE TABLE person_merge_grade (
  merge_id  BIGINT       NOT NULL REFERENCES person_merge (id),
  grade     VARCHAR(1)   NOT NULL,
  from_date DATE,
  set_by    VARCHAR(200) NOT NULL
);
CREATE TABLE person_merge_terms (
  merge_id   BIGINT       NOT NULL REFERENCES person_merge (id),
  terms_days INT,
  from_date  DATE         NOT NULL,
  set_by     VARCHAR(200) NOT NULL
);

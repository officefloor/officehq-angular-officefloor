-- A person's own terms are dated: a save with a from-date records the terms (NULL: none, so the
-- grade's or the sheet's serve) from that date, keeping the ones already recorded (one per
-- from-date; recording again on the same from-date replaces it). person.terms_days keeps the terms
-- from the beginning of time. A claim's due-by uses the terms in force on its date: the one with the
-- latest from-date on or before it, else person.terms_days.
CREATE TABLE person_terms_from (
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  person_id  BIGINT       NOT NULL REFERENCES person (id),
  terms_days INT          NULL CHECK (terms_days IS NULL OR terms_days >= 0),
  from_date  DATE         NOT NULL,
  set_by     VARCHAR(200) NOT NULL,
  set_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT person_terms_from_date UNIQUE (person_id, from_date)
);
CREATE INDEX person_terms_from_sheet ON person_terms_from (sheet_id, person_id);

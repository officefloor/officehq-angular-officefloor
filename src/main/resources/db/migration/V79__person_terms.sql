-- A person's own terms, each from a date: those with the latest from-date on or before a day are in
-- force that day (terms NULL: none, so the grade's or the sheet's apply). Before the first from-date
-- the person's terms column (from the beginning of time) applies. Saving terms from a date already
-- recorded replaces those.
CREATE TABLE person_terms (
  person_id BIGINT NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  from_date DATE   NOT NULL,
  terms     INT
);
CREATE INDEX person_terms_person ON person_terms(person_id, from_date);

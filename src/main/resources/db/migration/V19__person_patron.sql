-- A person's patrons: other people on the same sheet, each named once. Not the person themselves.
CREATE TABLE person_patron (
  person_id BIGINT NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  patron_id BIGINT NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  PRIMARY KEY (person_id, patron_id),
  CHECK (person_id <> patron_id)
);

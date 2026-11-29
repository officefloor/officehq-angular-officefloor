-- A person's patrons: other people on the same sheet the person names, one at a time. A person is
-- never their own patron, and names each patron at most once.
CREATE TABLE person_patron (
    sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id  BIGINT       NOT NULL REFERENCES person (id),
    patron_id  BIGINT       NOT NULL REFERENCES person (id),
    created_by VARCHAR(200) NOT NULL,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (person_id, patron_id),
    CHECK (person_id <> patron_id)
);
CREATE INDEX person_patron_sheet ON person_patron (sheet_id);

-- A person's patrons: other people on the same sheet they have named, each at most once.
CREATE TABLE person_patron (
    sheet_id  VARCHAR(200) NOT NULL,
    person_id BIGINT       NOT NULL,
    patron_id BIGINT       NOT NULL,
    PRIMARY KEY (person_id, patron_id)
);
CREATE INDEX person_patron_sheet ON person_patron (sheet_id);

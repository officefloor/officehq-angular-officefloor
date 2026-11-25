-- A person may name other people of the same sheet as their patrons, one at a time: never themselves, never the same
-- person twice. Their backing is their patrons' due-totals added up (n/a skipped).
CREATE TABLE patron (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    patron_id BIGINT NOT NULL REFERENCES person (id),
    PRIMARY KEY (person_id, patron_id),
    CHECK (person_id <> patron_id)
);
CREATE INDEX patron_sheet ON patron (sheet_id);

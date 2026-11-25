-- Each statement taken of a person, numbered from 1 in the order taken, with its due-total (as shown) and date, so
-- the last one can be cancelled and the person shows the one before it again. A person's statement_count is the
-- number of the last one kept here. Statements taken before this history began keep only the last one.
CREATE TABLE person_statement (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    seq INT NOT NULL,
    due_total VARCHAR(20),
    statement_date DATE,
    PRIMARY KEY (person_id, seq)
);
INSERT INTO person_statement (sheet_id, person_id, seq, due_total, statement_date)
    SELECT sheet_id, id, statement_count, statement_total, statement_date FROM person WHERE statement_count > 0;

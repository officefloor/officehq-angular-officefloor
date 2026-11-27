-- Each statement a person has taken, numbered from 1 in the order taken (seq), with its due-total (NULL = n/a)
-- and date, so the last one can be cancelled and the person shows the statement before it again. A person's
-- statements taken before this history was kept are known only by their last one.
CREATE TABLE person_statement (
    sheet_id       VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id      BIGINT       NOT NULL REFERENCES person (id),
    seq            INT          NOT NULL,
    due_total      DECIMAL(14,2),
    statement_date DATE         NOT NULL,
    PRIMARY KEY (sheet_id, person_id, seq)
);
INSERT INTO person_statement (sheet_id, person_id, seq, due_total, statement_date)
    SELECT sheet_id, id, statement_count, stated_total, statement_date FROM person
    WHERE statement_count > 0 AND statement_date IS NOT NULL;

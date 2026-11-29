-- Every statement taken of a person, numbered 1, 2, ... in the order taken, with its due-total (two
-- decimals, or n/a) and date. The person row keeps the last one's; cancelling the last statement
-- removes its row here and puts the one before it (or nothing) back on the person. People stated
-- before this table existed keep only their last statement here.
CREATE TABLE person_statement (
    sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id  BIGINT       NOT NULL REFERENCES person (id),
    seq        INT          NOT NULL,
    due_total  VARCHAR(20),
    stated_on  DATE,
    PRIMARY KEY (sheet_id, person_id, seq)
);
INSERT INTO person_statement (sheet_id, person_id, seq, due_total, stated_on)
    SELECT sheet_id, id, statement_count, stated_total, statement_date FROM person WHERE statement_count > 0;

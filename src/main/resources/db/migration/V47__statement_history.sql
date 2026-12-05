-- Each statement a person has had, oldest first (by id): its due-total in cents (NULL when n/a) and the
-- sheet's today it was taken on. Cancelling the last statement removes its row, so the row before it is
-- shown again. A person's statements taken before this was kept are carried over as their last one.
CREATE TABLE person_statement (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    person_id      BIGINT NOT NULL REFERENCES person (id),
    total_cents    BIGINT,
    statement_date DATE   NOT NULL
);
CREATE INDEX person_statement_person ON person_statement (person_id, id);
INSERT INTO person_statement (person_id, total_cents, statement_date)
    SELECT id, stated_total_cents, statement_date FROM person
    WHERE statement_count > 0 AND statement_date IS NOT NULL;

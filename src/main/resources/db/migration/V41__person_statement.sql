-- Every statement taken for a person, numbered 1, 2, ... in the order taken, with its due-total
-- (NULL: n/a) and date. The person's statement_count, stated_total and statement_date stay the
-- last one's; cancelling the last statement removes its row and shows the one before it (or none).
-- A person with statements before this change keeps only their last one here, numbered as their count.
CREATE TABLE person_statement (
  person_id      BIGINT NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  seq            INT    NOT NULL,
  due_total      DECIMAL(17, 2),
  statement_date DATE,
  PRIMARY KEY (person_id, seq)
);
INSERT INTO person_statement (person_id, seq, due_total, statement_date)
  SELECT id, statement_count, stated_total, statement_date FROM person WHERE statement_count > 0;

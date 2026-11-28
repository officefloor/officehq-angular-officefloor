-- Every statement taken for a person, in order (seq 1 is their first), with its due-total (null when
-- it was n/a) and date. Cancelling a person's last statement deletes its row; the person then shows
-- the row before it (or nothing). Statements taken before this table existed have no row.
CREATE TABLE statement (
    sheet_id       VARCHAR(200)   NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    person_id      BIGINT         NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    seq            INT            NOT NULL,
    due_total      DECIMAL(14, 2),
    statement_date DATE           NOT NULL,
    PRIMARY KEY (sheet_id, person_id, seq)
);

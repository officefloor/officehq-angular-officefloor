-- Each person's opening balance for a period: the sum of the amounts pasted for them and that period, added to their
-- live carried figure for it (a closed period keeps the carried figure fixed on closing).
CREATE TABLE person_opening (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    period_name VARCHAR(200) NOT NULL,
    person_id BIGINT NOT NULL REFERENCES person (id),
    amount DECIMAL(19, 2) NOT NULL,
    PRIMARY KEY (sheet_id, period_name, person_id)
);

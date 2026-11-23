-- A person's plans: an amount, a start date, every N days (N at least 1) and an end date, kept in the
-- order they were added (seq, also the plan's id on the sheet). made holds the plan dates (yyyy-MM-dd,
-- comma separated) it has already made a claim for.
CREATE TABLE sheet_plan (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    seq INT NOT NULL,
    person_id BIGINT NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    start_date DATE NOT NULL,
    every_days INT NOT NULL,
    end_date DATE NOT NULL,
    made VARCHAR(1000000) NOT NULL DEFAULT '',
    PRIMARY KEY (sheet_id, seq)
);

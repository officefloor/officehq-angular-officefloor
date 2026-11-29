-- The figures the audit last reported for each person on a sheet: their claimed and due-total (null
-- for n/a). After every change the figures are worked out again; a person whose figures moved (or who
-- has none recorded yet) gets a ROLLUP audit line and their row here is brought up to date.
CREATE TABLE rollup (
    sheet_id  VARCHAR(200)   NOT NULL REFERENCES sheet (id),
    person_id BIGINT         NOT NULL REFERENCES person (id),
    claimed   DECIMAL(14, 2) NOT NULL,
    due_total DECIMAL(14, 2),
    PRIMARY KEY (sheet_id, person_id)
);

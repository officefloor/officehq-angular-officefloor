-- Each person's due-total for a period, fixed when the period is closed (one row per person on the sheet then).
-- Reopening the period removes its rows, so the figures are live again. A person with no row for a closed period
-- (added after it was closed) shows 0.00 for it. A closed period's due-total is the sum of these figures.
CREATE TABLE person_period_due (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    period_name VARCHAR(200) NOT NULL,
    person_id BIGINT NOT NULL REFERENCES person (id),
    due_total DECIMAL(19, 2) NOT NULL,
    PRIMARY KEY (sheet_id, period_name, person_id)
);

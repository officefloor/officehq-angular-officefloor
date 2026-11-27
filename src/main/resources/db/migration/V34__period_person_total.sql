-- When a period is closed, each person on the sheet at that moment keeps their due-total for it
-- (the due of their counted claims dated in the period). A person without a row for a closed period
-- (added later) shows 0.00 for it. Reopening the period removes its rows, so the figures are live again.
CREATE TABLE period_person_total (
    sheet_id    VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    period_name VARCHAR(200)  NOT NULL,
    person_id   BIGINT        NOT NULL,
    total       DECIMAL(14,2) NOT NULL,
    PRIMARY KEY (sheet_id, period_name, person_id)
);

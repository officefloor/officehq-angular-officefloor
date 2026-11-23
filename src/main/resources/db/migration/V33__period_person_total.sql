-- Each person's due-total for a closed period, fixed when it was closed (one row per person on the
-- sheet at that moment). A person without a row shows 0.00 for the closed period. Reopening the
-- period deletes its rows: the figures are live again.
CREATE TABLE period_person_total (
    period_id BIGINT NOT NULL REFERENCES period(id),
    person_id BIGINT NOT NULL,
    total DECIMAL(14, 2) NOT NULL,
    PRIMARY KEY (period_id, person_id)
);

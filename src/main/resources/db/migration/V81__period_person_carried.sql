-- Each person's carried figure for a closed (or soft-closed) period: the due carried into it from
-- earlier periods, fixed when it was closed (one row per person on the sheet at that moment). A
-- person without a row shows 0.00 carried for the closed period. Reopening the period deletes its
-- rows: the carried figures are live again.
CREATE TABLE period_person_carried (
    period_id BIGINT NOT NULL REFERENCES period(id),
    person_id BIGINT NOT NULL,
    carried DECIMAL(14, 2) NOT NULL,
    PRIMARY KEY (period_id, person_id)
);

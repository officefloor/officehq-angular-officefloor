-- Each person's due-total for a closed period, fixed when it was closed (deleted when it is reopened).
-- A person with no row for a closed period (added after it was closed) shows 0.00 for it.
CREATE TABLE period_person_total (
    period_id BIGINT NOT NULL REFERENCES period (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    total DECIMAL(19, 2) NOT NULL,
    PRIMARY KEY (period_id, person_id)
);

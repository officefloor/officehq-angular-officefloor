-- Closing a period fixes each person's due-total for it (in cents) at that moment; reopening clears them.
-- A person with no row for a closed period shows 0.00 for it.
CREATE TABLE period_person_total (
    period_id BIGINT NOT NULL REFERENCES period (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    total_cents BIGINT NOT NULL,
    PRIMARY KEY (period_id, person_id)
);

-- Each person's opening balance for a period: the sum of the amounts pasted for them as opening balances. It
-- adds to their carried figure for the period (fixed into it when the period is closed or soft-closed).
CREATE TABLE period_opening (
    period_id BIGINT NOT NULL REFERENCES period (id) ON DELETE CASCADE,
    person_id BIGINT NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    amount DECIMAL(19, 2) NOT NULL,
    PRIMARY KEY (period_id, person_id)
);

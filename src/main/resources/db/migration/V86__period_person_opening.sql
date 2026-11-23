-- Each person's opening balance for a period: amounts pasted as opening balances, added together.
-- It is part of the person's carried figure for the period while the period is open (a close fixes
-- the carried figure, opening included).
CREATE TABLE period_person_opening (
    period_id BIGINT NOT NULL REFERENCES period(id),
    person_id BIGINT NOT NULL,
    amount DECIMAL(14, 2) NOT NULL,
    PRIMARY KEY (period_id, person_id)
);

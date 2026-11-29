-- Each person's opening balance for a period: pasted amounts added up, counted in the person's carried
-- figure for the period (live while it is open, fixed with the rest of the figure when it closes).
CREATE TABLE period_person_opening (
    period_id  BIGINT         NOT NULL REFERENCES period (id),
    person_id  BIGINT         NOT NULL,
    amount     DECIMAL(15, 2) NOT NULL,
    PRIMARY KEY (period_id, person_id)
);

-- Opening balances pasted onto a sheet: each person's opening figure per period (two decimals, 0.00 or
-- more), the sum of every amount pasted for them. It adds to their carried figure for that period.
CREATE TABLE opening_balance (
    sheet_id    VARCHAR(200)   NOT NULL,
    period_name VARCHAR(200)   NOT NULL,
    person_id   BIGINT         NOT NULL,
    amount      DECIMAL(19, 2) NOT NULL,
    PRIMARY KEY (sheet_id, period_name, person_id)
);

-- Each person's opening balance for a period of the sheet: added to their carried figure for it.
-- A pasted line adds its amount to the stored one. Removed with the period.
CREATE TABLE opening_balance (
    sheet_id    VARCHAR(200)   NOT NULL,
    period_name VARCHAR(200)   NOT NULL,
    person_id   BIGINT         NOT NULL,
    amount      DECIMAL(14, 2) NOT NULL,
    PRIMARY KEY (sheet_id, period_name, person_id),
    FOREIGN KEY (sheet_id, period_name) REFERENCES period (sheet_id, name) ON DELETE CASCADE
);

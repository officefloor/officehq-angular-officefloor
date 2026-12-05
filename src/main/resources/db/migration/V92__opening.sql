-- Opening balances pasted onto a sheet: each adds its amount (cents, 0 or more) to a person's carried figure for a
-- period. A person's opening for a period is the sum of their rows for it.
CREATE TABLE opening (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id     VARCHAR(200) NOT NULL,
    person_id    BIGINT       NOT NULL,
    period_id    BIGINT       NOT NULL,
    amount_cents BIGINT       NOT NULL
);
CREATE INDEX opening_sheet ON opening (sheet_id, period_id, person_id);

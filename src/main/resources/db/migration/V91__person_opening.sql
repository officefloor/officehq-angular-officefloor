-- Opening balances pasted onto a sheet: each line adds its amount to a person's carried figure for a period. One row
-- per person and period, holding the sum of the amounts pasted for it.
CREATE TABLE person_opening (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id    VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    person_id   BIGINT        NOT NULL REFERENCES person (id),
    period_name VARCHAR(500)  NOT NULL,
    amount      DECIMAL(14,2) NOT NULL
);
CREATE INDEX person_opening_sheet ON person_opening (sheet_id);
CREATE TABLE ASOF.person_opening (
    id          BIGINT        NOT NULL,
    sheet_id    VARCHAR(400)  NOT NULL,
    person_id   BIGINT        NOT NULL,
    period_name VARCHAR(500)  NOT NULL,
    amount      DECIMAL(14,2) NOT NULL
);
CREATE INDEX "ASOF_PERSON_OPENING_SHEET" ON ASOF.person_opening (sheet_id);

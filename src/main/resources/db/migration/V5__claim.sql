-- Claims a person makes on a sheet. Amounts are exact (two decimals, 0.00 or more); the date
-- defaults to the sheet's today when the claim is made. Listed newest first (by id descending).
CREATE TABLE claim (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    person_id BIGINT        NOT NULL REFERENCES person (id),
    amount    DECIMAL(14,2) NOT NULL CHECK (amount >= 0),
    claim_date DATE         NOT NULL,
    note      VARCHAR(2000) NOT NULL DEFAULT ''
);
CREATE INDEX claim_person ON claim (sheet_id, person_id, id);

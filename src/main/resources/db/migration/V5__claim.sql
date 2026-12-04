-- Claims a person makes: an amount (kept in cents, 0 or more), a date and a note (may be empty).
-- Listed newest first (by id, descending).
CREATE TABLE claim (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id     VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id    BIGINT       NOT NULL REFERENCES person (id),
    amount_cents BIGINT       NOT NULL CHECK (amount_cents >= 0),
    claim_date   DATE         NOT NULL,
    note         VARCHAR(2000) NOT NULL DEFAULT ''
);
CREATE INDEX claim_sheet ON claim (sheet_id, person_id, id);

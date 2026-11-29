-- A claim made by a person on a sheet: an amount (0.00 or more, two decimals), a date (the sheet's
-- today when none is given) and a note (may be empty). Claims are listed newest first, which is
-- the reverse order of their ids.
CREATE TABLE claim (
    id         BIGINT         AUTO_INCREMENT PRIMARY KEY,
    sheet_id   VARCHAR(200)   NOT NULL REFERENCES sheet (id),
    person_id  BIGINT         NOT NULL REFERENCES person (id),
    amount     DECIMAL(15, 2) NOT NULL CHECK (amount >= 0),
    claim_date DATE           NOT NULL,
    note       VARCHAR(1000)  NOT NULL DEFAULT '',
    created_by VARCHAR(200)   NOT NULL,
    created_at TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX claim_sheet ON claim (sheet_id, id);
CREATE INDEX claim_person ON claim (person_id, id);

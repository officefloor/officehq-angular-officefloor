-- A person's past retirements: a retired person who is unretired keeps their retirement here, from the date they
-- were retired from to the sheet's today when they were unretired (in the order they ended: id). A claim dated
-- after the from and before the to of a past retirement is refused, as a claim after a retirement is.
CREATE TABLE person_retirement (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT       NOT NULL REFERENCES person (id),
    from_date DATE         NOT NULL,
    to_date   DATE         NOT NULL
);
CREATE INDEX person_retirement_sheet ON person_retirement (sheet_id);
CREATE TABLE ASOF.person_retirement (
    id        BIGINT       NOT NULL,
    sheet_id  VARCHAR(400) NOT NULL,
    person_id BIGINT       NOT NULL,
    from_date DATE         NOT NULL,
    to_date   DATE         NOT NULL
);
CREATE INDEX "ASOF_PERSON_RETIREMENT_SHEET" ON ASOF.person_retirement (sheet_id);

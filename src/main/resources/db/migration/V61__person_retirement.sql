-- A person's past retirements: each from the date they were retired from to the day they were
-- unretired. Claims dated after the from and before the to are refused, as after a retirement.
CREATE TABLE person_retirement (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    person_id BIGINT       NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    from_date DATE         NOT NULL,
    to_date   DATE         NOT NULL
);
CREATE INDEX person_retirement_sheet ON person_retirement (sheet_id, person_id, from_date);

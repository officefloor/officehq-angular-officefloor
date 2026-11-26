-- A retired person may be unretired on the sheet's today: their retirement is cleared from the person and kept here
-- as a past retirement, from its from-date to the day they were unretired. A claim dated after the from-date and
-- before the to-date of a past retirement is refused, as one after a retirement is. retired_on is the sheet's today
-- the retirement was made (as on the person), so a statement as of a date in between still sees it.
CREATE TABLE person_retirement (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    from_date DATE NOT NULL,
    to_date DATE NOT NULL,
    retired_on DATE
);
CREATE INDEX person_retirement_sheet ON person_retirement (sheet_id, person_id, id);

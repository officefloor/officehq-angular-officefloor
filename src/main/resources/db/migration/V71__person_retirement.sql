-- A retired person can be unretired: the retirement ends on the sheet's today that day and is kept as a past
-- retirement (from its from-date to the day unretired). No claim of theirs dated after the from-date and
-- before the to-date of a past retirement can be added or edited.
CREATE TABLE person_retirement (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    from_date DATE NOT NULL,
    to_date DATE NOT NULL
);
CREATE INDEX person_retirement_sheet ON person_retirement (sheet_id, person_id, id);

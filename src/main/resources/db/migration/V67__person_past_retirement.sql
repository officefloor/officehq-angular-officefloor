-- A person's past retirements: each kept when they are unretired, from the date they were retired
-- from to the sheet's today when they were unretired. No claim dated after from_date and before
-- to_date may be added to them.
CREATE TABLE person_past_retirement (
    person_id BIGINT NOT NULL REFERENCES person(id),
    from_date DATE NOT NULL,
    to_date DATE NOT NULL
);
CREATE INDEX person_past_retirement_person ON person_past_retirement(person_id);

-- A person's holds, each from its from-date (null: from the beginning of time) to its to-date
-- (inclusive; null: open-ended). A person may have several over time. Their OPEN (and PENDING)
-- claims dated within a hold, not bound by a statement, count in no live total. person.held is no
-- longer read; a person held before keeps a hold over all dates.
CREATE TABLE person_hold (
    person_id BIGINT NOT NULL REFERENCES person(id),
    from_date DATE,
    to_date DATE
);
CREATE INDEX person_hold_person ON person_hold(person_id);
INSERT INTO person_hold (person_id, from_date, to_date) SELECT id, NULL, NULL FROM person WHERE held;

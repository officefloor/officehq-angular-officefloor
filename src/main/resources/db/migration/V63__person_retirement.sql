-- A retired person can be unretired: their retirement is then kept as a past retirement, from its date to the day
-- they were unretired. A claim dated after the from-date and before the to-date of a past retirement is refused,
-- as a claim dated after a retirement is.
CREATE TABLE person_retirement (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  person_id BIGINT NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  from_date DATE NOT NULL,
  to_date   DATE NOT NULL
);
CREATE INDEX person_retirement_person ON person_retirement(person_id, id);

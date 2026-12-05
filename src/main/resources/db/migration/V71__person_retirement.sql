-- A person's past retirements: each from its from-date to the day they were unretired. While one is past, a claim
-- of theirs dated after its from and before its to is refused, as one after a current retirement is.
CREATE TABLE person_retirement (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    person_id BIGINT NOT NULL,
    from_date DATE NOT NULL,
    to_date DATE NOT NULL
);

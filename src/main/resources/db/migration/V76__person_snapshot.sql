-- A person's snapshot lines: one kept each time the sheet's today changes (with its SNAPSHOT audit
-- record), holding the day being left and the person's due-total as it stood on that day.
CREATE TABLE person_snapshot (
    person_id BIGINT NOT NULL REFERENCES person(id),
    seq INT NOT NULL,
    day_left DATE,
    due_total VARCHAR(32) NOT NULL,
    PRIMARY KEY (person_id, seq)
);

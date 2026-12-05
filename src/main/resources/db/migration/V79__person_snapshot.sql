-- A person's snapshots: one per SNAPSHOT written for them when the sheet's today changed, with the day being left
-- and their due-total on it in cents (NULL: n/a).
CREATE TABLE person_snapshot (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    person_id BIGINT NOT NULL,
    left_date DATE NOT NULL,
    due_cents BIGINT
);

-- One line per SNAPSHOT written for a person: the day being left and their due-total on it (null: n/a). The id keeps the order.
CREATE TABLE person_snapshot (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  person_id BIGINT NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  snapshot_day DATE NOT NULL,
  due_total DECIMAL(19, 2)
);

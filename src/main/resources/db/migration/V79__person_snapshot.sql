-- One row per SNAPSHOT written for a person when the sheet's today changes: the day being left and
-- the person's due-total on it, as written in the audit line (a money figure, or n/a).
CREATE TABLE person_snapshot (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  person_id  BIGINT       NOT NULL REFERENCES person (id),
  snapshot_day DATE         NOT NULL,
  due_total  VARCHAR(40)  NOT NULL,
  created_by VARCHAR(200) NOT NULL,
  created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX person_snapshot_sheet ON person_snapshot (sheet_id, person_id);

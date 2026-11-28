-- A person's snapshot lines: one per SNAPSHOT written for them when the sheet's today was changed,
-- with the day being left and their due-total then (NULL: n/a).
CREATE TABLE person_snapshot (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200)   NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    person_id BIGINT         NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    snapshot_date DATE         NOT NULL,
    due_total DECIMAL(19, 2) NULL
);
CREATE INDEX person_snapshot_sheet ON person_snapshot (sheet_id, person_id, id);

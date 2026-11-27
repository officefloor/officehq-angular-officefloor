-- A person's snapshot lines: one per SNAPSHOT line written for them when the sheet's today moved, with the day being
-- left and their due-total on it (two decimals; NULL = n/a), in the order they were written (id).
CREATE TABLE person_snapshot (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT       NOT NULL REFERENCES person (id),
    taken_on  DATE         NOT NULL,
    due_total DECIMAL(14, 2)
);
CREATE INDEX person_snapshot_sheet ON person_snapshot (sheet_id);
CREATE TABLE ASOF.person_snapshot (
    id        BIGINT       NOT NULL,
    sheet_id  VARCHAR(400) NOT NULL,
    person_id BIGINT       NOT NULL,
    taken_on  DATE         NOT NULL,
    due_total DECIMAL(14, 2)
);
CREATE INDEX "ASOF_PERSON_SNAPSHOT_SHEET" ON ASOF.person_snapshot (sheet_id);

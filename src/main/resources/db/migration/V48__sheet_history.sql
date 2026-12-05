-- The sheet's history: after each change, the sheet's people, claims, rates and dated settings as they then
-- stood (serialized), with the sheet's today when the change was made. A statement as of a date reads the
-- latest one made while the sheet's today was on or before that date.
CREATE TABLE sheet_snapshot (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL,
    today    DATE         NOT NULL,
    data     BLOB         NOT NULL
);
CREATE INDEX sheet_snapshot_sheet ON sheet_snapshot (sheet_id, today, id);

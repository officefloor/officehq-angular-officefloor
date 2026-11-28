-- A sheet's notes: the text (trimmed, never blank), who added it and the sheet's today when it was
-- added. Listed newest first; an as-of view shows those added while the sheet's today was on or
-- before the as-of date (through the change history, like every sheet table).
CREATE TABLE sheet_note (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id   VARCHAR(200)  NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    added_on   DATE          NOT NULL,
    added_by   VARCHAR(200)  NOT NULL,
    text       VARCHAR(2000) NOT NULL
);

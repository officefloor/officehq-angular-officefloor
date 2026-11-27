-- The sheet's notes, in the order added: the text, the user who added it and the sheet's today then. Not
-- snapshotted: a view as of a date shows those whose note_date is on or before it.
CREATE TABLE sheet_note (
    sheet_id  VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    seq       BIGINT        NOT NULL,
    user_name VARCHAR(200),
    note_date DATE          NOT NULL,
    text      VARCHAR(2000) NOT NULL,
    PRIMARY KEY (sheet_id, seq)
);

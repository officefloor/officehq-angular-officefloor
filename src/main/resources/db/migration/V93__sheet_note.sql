-- The sheet's notes, in the order added (seq): the text, who added it and the sheet's today then.
CREATE TABLE sheet_note (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    seq INTEGER NOT NULL,
    text VARCHAR(1000) NOT NULL,
    added_by VARCHAR(255) NOT NULL,
    added_on DATE NOT NULL,
    PRIMARY KEY (sheet_id, seq)
);

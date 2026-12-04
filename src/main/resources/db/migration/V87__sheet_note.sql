-- A sheet's notes: text, who added it and the sheet's today when it was added; listed newest first.
CREATE TABLE sheet_note (
    sheet_id VARCHAR(200) NOT NULL,
    seq      BIGINT NOT NULL,
    added_on DATE NOT NULL,
    added_by VARCHAR(200) NOT NULL,
    text     VARCHAR(2000) NOT NULL,
    PRIMARY KEY (sheet_id, seq)
);

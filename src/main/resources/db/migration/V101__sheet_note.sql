-- Notes of a sheet: a text, who added it and the sheet's today when it was added, listed newest first.
CREATE TABLE sheet_note (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    added_on DATE NOT NULL,
    added_by VARCHAR(200) NOT NULL,
    note_text VARCHAR(4000) NOT NULL
);

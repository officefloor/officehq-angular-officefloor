-- A sheet's claim templates: a (trimmed) name, unique on its sheet, with the amount and note a claim made from
-- it is given at that moment. Saving a name again replaces its amount and note.
CREATE TABLE claim_template (
    sheet_id VARCHAR(200)   NOT NULL,
    name     VARCHAR(200)   NOT NULL,
    amount   DECIMAL(16, 2) NOT NULL,
    note     VARCHAR(2000)  NOT NULL,
    seq      BIGINT         NOT NULL,
    PRIMARY KEY (sheet_id, name)
);

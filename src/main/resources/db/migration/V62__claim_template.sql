-- The sheet's claim templates: a name (trimmed, unique on the sheet), an amount and a note. Saving a name again
-- replaces that template. A claim made from a template copies its amount and note at that moment.
CREATE TABLE claim_template (
    sheet_id VARCHAR(200)   NOT NULL REFERENCES sheet (id),
    name     VARCHAR(200)   NOT NULL,
    amount   DECIMAL(16, 2) NOT NULL,
    note     VARCHAR(2000)  NOT NULL,
    PRIMARY KEY (sheet_id, name)
);
CREATE TABLE ASOF.claim_template (
    sheet_id VARCHAR(400)   NOT NULL,
    name     VARCHAR(200)   NOT NULL,
    amount   DECIMAL(16, 2) NOT NULL,
    note     VARCHAR(2000)  NOT NULL
);
CREATE INDEX "ASOF_CLAIM_TEMPLATE_SHEET" ON ASOF.claim_template (sheet_id);

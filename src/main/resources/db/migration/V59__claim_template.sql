-- The sheet's claim templates: a name (unique on the sheet), an amount and a note. A claim made from
-- one copies its amount and note; nothing links the claim to the template.
CREATE TABLE sheet_claim_template (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    name VARCHAR(255) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    note VARCHAR(1000) NOT NULL,
    PRIMARY KEY (sheet_id, name)
);

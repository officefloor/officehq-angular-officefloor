-- A sheet's claim templates: a name (trimmed, unique on the sheet), an amount (as the claim form
-- takes it) and a note. Saving a name again replaces its amount and note. A claim made from a template
-- copies its amount and note at that moment; later changes to the template leave it as it is.
CREATE TABLE claim_template (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200)   NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    name     VARCHAR(200)   NOT NULL,
    amount   DECIMAL(14, 2) NOT NULL,
    note     VARCHAR(1000)  NOT NULL,
    CONSTRAINT claim_template_unique UNIQUE (sheet_id, name)
);

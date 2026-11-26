-- A sheet's claim templates: a name (trimmed, non-blank, once per sheet), an amount and a note, as the claim form takes them.
-- Saving a name again replaces its amount and note. A claim made from a template copies them; it keeps no link to it.
CREATE TABLE claim_template (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    name VARCHAR(200) NOT NULL,
    amount DECIMAL(16, 2) NOT NULL,
    note VARCHAR(1000) NOT NULL,
    CONSTRAINT claim_template_unique UNIQUE (sheet_id, name)
);

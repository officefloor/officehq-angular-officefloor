-- A sheet's claim templates: a name (trimmed, unique per sheet), an amount in cents and a note. Saving a name
-- again replaces its amount and note. A claim made from a template copies them, so later changes leave it alone.
CREATE TABLE claim_template (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id     VARCHAR(200) NOT NULL REFERENCES sheet (id),
    name         VARCHAR(200) NOT NULL,
    amount_cents BIGINT NOT NULL,
    note         VARCHAR(2000) NOT NULL,
    UNIQUE (sheet_id, name)
);

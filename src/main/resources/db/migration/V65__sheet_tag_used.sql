-- Tags once carried by claims that have since left the sheet (transferred with their person), so a
-- tag once used on the sheet stays listed.
CREATE TABLE sheet_tag_used (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    tag      VARCHAR(200) NOT NULL,
    CONSTRAINT sheet_tag_used_unique UNIQUE (sheet_id, tag)
);

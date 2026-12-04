-- The crews of a sheet: trimmed, non-blank names, each at most once, each with a lead (a person of the sheet);
-- listed in the order added.
CREATE TABLE crew (
    sheet_id VARCHAR(200) NOT NULL,
    name     VARCHAR(200) NOT NULL,
    lead_id  BIGINT       NOT NULL,
    seq      BIGINT       NOT NULL,
    PRIMARY KEY (sheet_id, name)
);

-- A crew's members: a person of the sheet, at most once per crew and never the crew's lead; listed in the order added.
CREATE TABLE crew_member (
    sheet_id  VARCHAR(200) NOT NULL,
    crew      VARCHAR(200) NOT NULL,
    person_id BIGINT       NOT NULL,
    seq       BIGINT       NOT NULL,
    PRIMARY KEY (sheet_id, crew, person_id)
);

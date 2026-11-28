-- A sheet's crews: a name (trimmed, unique on the sheet) and a lead (a person on the sheet), in the order added.
CREATE TABLE crew (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    name     VARCHAR(200) NOT NULL,
    lead_id  BIGINT       NOT NULL,
    CONSTRAINT crew_unique UNIQUE (sheet_id, name)
);
-- A crew's members: people on the sheet, each at most once per crew and never the crew's lead.
CREATE TABLE crew_member (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    crew_id   BIGINT       NOT NULL REFERENCES crew (id) ON DELETE CASCADE,
    person_id BIGINT       NOT NULL,
    CONSTRAINT crew_member_unique UNIQUE (crew_id, person_id)
);

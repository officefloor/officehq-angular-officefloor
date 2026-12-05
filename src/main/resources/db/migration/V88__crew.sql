-- The sheet's crews: each name at most once per sheet, listed in the order added, with a lead chosen from the
-- sheet's people. A crew's members are other people on the sheet, each at most once per crew (never its lead).
-- A crew goes with its lead, and a membership with its person, when that person leaves the store.
CREATE TABLE crew (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    name     VARCHAR(200) NOT NULL,
    lead_id  BIGINT       NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    UNIQUE (sheet_id, name)
);
CREATE TABLE crew_member (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    crew_id   BIGINT NOT NULL REFERENCES crew (id) ON DELETE CASCADE,
    person_id BIGINT NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    UNIQUE (crew_id, person_id)
);

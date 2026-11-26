-- A sheet's crews: trimmed, non-blank names, each at most once per sheet, listed in the order they were added, each
-- with a lead chosen from the sheet's people (null once the lead has left the sheet).
CREATE TABLE crew (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    name VARCHAR(200) NOT NULL,
    lead_id BIGINT REFERENCES person (id),
    CONSTRAINT crew_unique UNIQUE (sheet_id, name)
);
-- A crew's members: people of the sheet other than its lead, each at most once per crew, in the order added.
CREATE TABLE crew_member (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    crew_id BIGINT NOT NULL REFERENCES crew (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    CONSTRAINT crew_member_unique UNIQUE (crew_id, person_id)
);

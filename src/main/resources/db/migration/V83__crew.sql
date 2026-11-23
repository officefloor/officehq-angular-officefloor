-- The sheet's crews: a name (trimmed, unique on the sheet) and a lead (a person on the sheet), kept in
-- the order they were added.
CREATE TABLE sheet_crew (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    name VARCHAR(255) NOT NULL,
    lead_id BIGINT NOT NULL,
    seq INT NOT NULL,
    PRIMARY KEY (sheet_id, name)
);
-- A crew's members: people on the sheet (never the crew's lead, at most once per crew), kept in the
-- order they were added. A person can be in several crews.
CREATE TABLE sheet_crew_member (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    crew_name VARCHAR(255) NOT NULL,
    person_id BIGINT NOT NULL,
    seq INT NOT NULL,
    PRIMARY KEY (sheet_id, crew_name, person_id)
);

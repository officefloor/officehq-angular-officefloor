-- The sheet's crews: a name (trimmed, unique on the sheet) and a lead (a person on the sheet), listed in the order
-- added (seq).
CREATE TABLE crew (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    seq      BIGINT       NOT NULL,
    name     VARCHAR(200) NOT NULL,
    lead_id  BIGINT       NOT NULL,
    PRIMARY KEY (sheet_id, name)
);
-- A crew's members: a person on the sheet, at most once per crew and never its lead, listed in the order added (seq).
CREATE TABLE crew_member (
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    crew_name VARCHAR(200) NOT NULL,
    person_id BIGINT       NOT NULL,
    seq       BIGINT       NOT NULL,
    PRIMARY KEY (sheet_id, crew_name, person_id)
);
CREATE TABLE ASOF.crew (
    sheet_id VARCHAR(400) NOT NULL,
    seq      BIGINT       NOT NULL,
    name     VARCHAR(200) NOT NULL,
    lead_id  BIGINT       NOT NULL
);
CREATE INDEX "ASOF_CREW_SHEET" ON ASOF.crew (sheet_id);
CREATE TABLE ASOF.crew_member (
    sheet_id  VARCHAR(400) NOT NULL,
    crew_name VARCHAR(200) NOT NULL,
    person_id BIGINT       NOT NULL,
    seq       BIGINT       NOT NULL
);
CREATE INDEX "ASOF_CREW_MEMBER_SHEET" ON ASOF.crew_member (sheet_id);

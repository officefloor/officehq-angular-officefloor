-- A sheet's crews: a name (trimmed, unique on the sheet) and a lead (a person of the sheet), listed in the order added.
CREATE TABLE crew (
  sheet_id       VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  name           VARCHAR(200) NOT NULL,
  lead_person_id BIGINT       NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  position       INT          NOT NULL,
  PRIMARY KEY (sheet_id, name)
);
-- A crew's members: people of the sheet other than the lead, each at most once, listed in the order added.
CREATE TABLE crew_member (
  sheet_id  VARCHAR(200) NOT NULL,
  crew_name VARCHAR(200) NOT NULL,
  person_id BIGINT       NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  position  INT          NOT NULL,
  PRIMARY KEY (sheet_id, crew_name, person_id),
  FOREIGN KEY (sheet_id, crew_name) REFERENCES crew(sheet_id, name) ON DELETE CASCADE
);

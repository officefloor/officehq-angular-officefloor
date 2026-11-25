-- The sheet's crews, in the order added. A crew's name (trimmed) is unique on its sheet; its lead
-- is a person of the sheet.
CREATE TABLE crew (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
  name      VARCHAR(200) NOT NULL,
  lead_id   BIGINT       NOT NULL,
  added_by  VARCHAR(200) NOT NULL,
  UNIQUE (sheet_id, name)
);
-- A crew's members, in the order added: each a person of the sheet, at most once per crew and never
-- its lead.
CREATE TABLE crew_member (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  crew_id    BIGINT       NOT NULL REFERENCES crew (id),
  person_id  BIGINT       NOT NULL,
  added_by   VARCHAR(200) NOT NULL,
  UNIQUE (crew_id, person_id)
);

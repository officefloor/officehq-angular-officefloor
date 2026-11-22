-- A sheet's claim templates: a name (trimmed, unique on the sheet), an amount and a note, listed in the
-- order first saved. Saving a name again replaces its amount and note. Claims made from a template copy
-- its amount and note at that moment.
CREATE TABLE claim_template (
  sheet_id VARCHAR(200)   NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  name     VARCHAR(200)   NOT NULL,
  amount   DECIMAL(14, 2) NOT NULL,
  note     VARCHAR(1000)  NOT NULL DEFAULT '',
  position INT            NOT NULL,
  PRIMARY KEY (sheet_id, name)
);

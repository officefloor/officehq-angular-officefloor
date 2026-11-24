-- Claims on a person: an amount (in cents, 0 or more), a date and a note (may be empty).
-- Listed newest first (by id).
CREATE TABLE claim (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id     VARCHAR(200)  NOT NULL REFERENCES sheet (id),
  person_id    BIGINT        NOT NULL REFERENCES person (id),
  amount_cents BIGINT        NOT NULL CHECK (amount_cents >= 0),
  claim_date   DATE          NOT NULL,
  note         VARCHAR(1000) NOT NULL DEFAULT '',
  created_by   VARCHAR(200)  NOT NULL,
  created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX claim_sheet ON claim (sheet_id, person_id, id);

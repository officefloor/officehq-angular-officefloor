-- A person's statements: each records the person's due-total when it was taken (two decimals, or
-- n/a) and the sheet's today then. A statement binds every claim of the person that counts (OPEN or
-- SETTLED) to the due figure it had then: stated = TRUE and stated_cents the figure (NULL when no
-- rate applied). A claim that did not count at the person's latest statement is unbound again.
CREATE TABLE statement (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id),
  person_id   BIGINT       NOT NULL REFERENCES person (id),
  due_total   VARCHAR(40)  NOT NULL,
  claims      INT          NOT NULL,
  taken_on    DATE         NOT NULL,
  taken_by    VARCHAR(200) NOT NULL,
  taken_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX statement_sheet ON statement (sheet_id, person_id, id);
ALTER TABLE claim ADD COLUMN stated BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE claim ADD COLUMN stated_cents BIGINT;

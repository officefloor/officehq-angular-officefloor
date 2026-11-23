-- A claim bound by a statement: stated is true while the person's last statement bound it, and
-- stated_due holds the figure it was bound to (null when it had none, n/a). A bound claim shows and
-- totals stated_due instead of its live figure (a settled claim's settled_due still comes first).
-- The person's next statement rebinds every counting claim and unbinds the rest.
ALTER TABLE claim ADD COLUMN stated BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE claim ADD COLUMN stated_due DECIMAL(14, 2);
-- Statements taken of a person: the sheet's today when taken, the person's due-total then (its text,
-- e.g. "3.02" or "n/a") and how many of their claims counted. Kept apart from the person so taking
-- one does not raise the person's version.
CREATE TABLE statement (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    person_id BIGINT NOT NULL REFERENCES person(id),
    taken_on DATE NOT NULL,
    due_total VARCHAR(20) NOT NULL,
    claims INT NOT NULL
);
CREATE INDEX statement_sheet ON statement(sheet_id);

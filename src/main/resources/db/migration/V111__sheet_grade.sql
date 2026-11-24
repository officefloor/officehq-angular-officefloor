-- Grades added to a sheet beyond the built-in A, B and C: a code of one to three capital letters,
-- listed in the order they were added. Every grade column widens to hold such a code.
CREATE TABLE sheet_grade (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    seq INT NOT NULL,
    grade VARCHAR(3) NOT NULL,
    PRIMARY KEY (sheet_id, seq)
);
ALTER TABLE person ALTER COLUMN grade VARCHAR(3);
ALTER TABLE rate ALTER COLUMN grade VARCHAR(3);
ALTER TABLE person_grade ALTER COLUMN grade VARCHAR(3);
ALTER TABLE sheet ALTER COLUMN default_grade VARCHAR(3);
ALTER TABLE sheet_retired_grade ALTER COLUMN grade VARCHAR(3);

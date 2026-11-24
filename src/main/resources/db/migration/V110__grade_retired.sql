-- The sheet's retired grades: a retired grade cannot be chosen for a person (people already on it keep it).
CREATE TABLE sheet_retired_grade (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    grade VARCHAR(1) NOT NULL,
    PRIMARY KEY (sheet_id, grade)
);

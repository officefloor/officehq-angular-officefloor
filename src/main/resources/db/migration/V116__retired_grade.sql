-- The grades retired on a sheet: a retired grade cannot be chosen for a person (people already on it keep it).
CREATE TABLE retired_grade (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade    VARCHAR(10)  NOT NULL,
    PRIMARY KEY (sheet_id, grade)
);

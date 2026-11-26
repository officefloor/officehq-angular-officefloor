-- Grades added to a sheet beyond A, B and C: a code of one to three capital letters, each at most once per sheet,
-- listed after A, B and C in the order they were added. Grades are not dated: the sheet is keyed by owner_sheet
-- (not sheet_id) so the as-of view, which rebuilds the tables keyed by sheet_id as of a date, keeps every grade.
CREATE TABLE grade_added (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_sheet VARCHAR(200) NOT NULL,
    grade VARCHAR(20) NOT NULL,
    CONSTRAINT grade_added_unique UNIQUE (owner_sheet, grade)
);
